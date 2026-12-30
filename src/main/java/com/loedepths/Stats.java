package com.loedepths;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

/** Mana, stamina and class armor balance for the base mod's armor. */
public class Stats {
    public static float clientMana, clientStamina;
    public static int clientMaxMana = 100, clientMaxStamina = 100;

    public record Bars(float mana, float stamina, int maxMana, int maxStamina) {
        static void encode(Bars b, FriendlyByteBuf f) {
            f.writeFloat(b.mana); f.writeFloat(b.stamina); f.writeInt(b.maxMana); f.writeInt(b.maxStamina);
        }
        static Bars decode(FriendlyByteBuf f) { return new Bars(f.readFloat(), f.readFloat(), f.readInt(), f.readInt()); }
        static void handle(Bars b, Supplier<NetworkEvent.Context> ctx) {
            clientMana = b.mana; clientStamina = b.stamina; clientMaxMana = b.maxMana; clientMaxStamina = b.maxStamina;
            ctx.get().setPacketHandled(true);
        }
    }

    public static void register() {
        Tree.NET.messageBuilder(Bars.class, 2).encoder(Bars::encode).decoder(Bars::decode)
            .consumerMainThread(Bars::handle).add();
    }

    private static String cls(Player p) { return p.getPersistentData().getCompound("LegendsOfEternity").getString("Class"); }

    // max mana, max stamina, mana per second, stamina per second
    private static float[] limits(Player p) {
        float[] base = base(cls(p));
        base[0] += Tree.sum(p, "MANA");
        base[1] += Tree.sum(p, "STAMINA");
        base[2] += Tree.sum(p, "MREGEN");
        base[3] += Tree.sum(p, "SREGEN");
        return base;
    }

    private static float[] base(String cls) {
        return switch (cls) {
            case "archer" -> new float[]{100, 125, 2, 33};
            case "assassin" -> new float[]{80, 200, 2, 25};
            case "mage" -> new float[]{200, 70, 5, 20};
            default -> new float[]{100, 100, 2, 23};
        };
    }

    private static CompoundTag bars(Player p) {
        CompoundTag t = p.getPersistentData().getCompound("loe_bars");
        if (!t.contains("Mana")) {
            float[] max = limits(p);
            t.putFloat("Mana", max[0]);
            t.putFloat("Stamina", max[1]);
        }
        p.getPersistentData().put("loe_bars", t);
        return t;
    }

    private static void send(ServerPlayer p) {
        CompoundTag t = bars(p);
        float[] max = limits(p);
        Tree.NET.send(PacketDistributor.PLAYER.with(() -> p),
            new Bars(t.getFloat("Mana"), t.getFloat("Stamina"), (int) max[0], (int) max[1]));
    }

    private static void change(ServerPlayer p, String key, float amount) {
        if (p.isCreative() || p.isSpectator()) return;
        CompoundTag t = bars(p);
        float max = limits(p)[key.equals("Mana") ? 0 : 1];
        t.putFloat(key, Math.max(0, Math.min(max, t.getFloat(key) + amount)));
        // exhausted: slow walking and slow attacks
        if (key.equals("Stamina") && t.getFloat(key) < 1) {
            p.setSprinting(false);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 1, false, false));
        }
        send(p);
    }

    public static boolean spend(ServerPlayer p, float mana, float stamina) {
        if (p.isCreative()) return true;
        CompoundTag t = bars(p);
        if (t.getFloat("Mana") < mana || t.getFloat("Stamina") < stamina) return false;
        change(p, "Mana", -mana);
        change(p, "Stamina", -stamina);
        return true;
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        CompoundTag t = bars(p);
        boolean crouch = p.isCrouching();
        if (crouch && !t.getBoolean("Crouch")) change(p, "Stamina", -8);
        t.putBoolean("Crouch", crouch);
        if (p.tickCount % 20 != 0) return;
        Tree.sync(p);
        float[] max = limits(p);
        change(p, "Mana", max[2]);
        change(p, "Stamina", p.isSprinting() ? -1 : max[3]);
        send(p);
    }

    @SubscribeEvent
    public void jump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) change(p, "Stamina", -10);
    }

    // class weapons of the base mod are named <material>_<type>; boss weapons are not restricted
    private static boolean forbidden(Player p, ItemStack s) {
        var id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (p.level().isClientSide || id == null || !id.getNamespace().equals("legends_of_eternity")) return false;
        String path = id.getPath();
        if (!path.matches("(wooden|stone|iron|golden|diamond|netherite)_(greatsword|dagger|staff|bow)")) return false;
        String owner = path.endsWith("greatsword") ? "warrior" : path.endsWith("dagger") ? "assassin"
            : path.endsWith("staff") ? "mage" : "archer";
        if (owner.equals(cls(p))) return false;
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Це зброя іншого класу"), true);
        return true;
    }

    @SubscribeEvent
    public void attack(net.minecraftforge.event.entity.player.AttackEntityEvent e) {
        if (forbidden(e.getEntity(), e.getEntity().getMainHandItem())) e.setCanceled(true);
    }

    @SubscribeEvent
    public void use(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        if (forbidden(e.getEntity(), e.getItemStack())) e.setCanceled(true);
    }

    @SubscribeEvent
    public void shoot(net.minecraftforge.event.entity.player.ArrowLooseEvent e) {
        if (forbidden(e.getEntity(), e.getBow())) e.setCanceled(true);
    }

    // puts every base mod recipe into the recipe book
    @SubscribeEvent
    public void recipes(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            p.awardRecipes(p.server.getRecipeManager().getRecipes().stream()
                .filter(r -> r.getId().getNamespace().equals("legends_of_eternity")).toList());
    }

    private static boolean isArmor(ItemStack s, String cls) {
        var id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return s.getItem() instanceof ArmorItem && id != null && id.getNamespace().equals("legends_of_eternity")
            && id.getPath().startsWith(cls + "_");
    }

    private static int pieces(Player p, String cls) {
        int n = 0;
        for (ItemStack s : p.getArmorSlots()) if (isArmor(s, cls)) n++;
        return n;
    }

    @SubscribeEvent
    public void armor(ItemAttributeModifierEvent e) {
        ItemStack s = e.getItemStack();
        if (!(s.getItem() instanceof ArmorItem a) || e.getSlotType() != a.getEquipmentSlot()) return;
        for (String cls : new String[]{"warrior", "archer", "assassin", "mage"}) {
            if (!isArmor(s, cls)) continue;
            double factor = switch (cls) { case "warrior" -> 1.7; case "archer" -> 0.9; case "assassin" -> 0.55; default -> 0.35; };
            double speed = switch (cls) { case "warrior" -> -0.06; case "archer" -> 0.02; case "assassin" -> 0.08; default -> 0; };
            int slot = e.getSlotType().getIndex();
            e.removeAttribute(Attributes.ARMOR);
            add(e, Attributes.ARMOR, slot, 1, Math.max(1, Math.round(a.getDefense() * factor)), AttributeModifier.Operation.ADDITION);
            if (speed != 0) add(e, Attributes.MOVEMENT_SPEED, slot, 2, speed, AttributeModifier.Operation.MULTIPLY_TOTAL);
            if (cls.equals("warrior")) add(e, Attributes.MAX_HEALTH, slot, 3, 2, AttributeModifier.Operation.ADDITION);
            if (cls.equals("assassin")) add(e, Attributes.ATTACK_SPEED, slot, 4, 0.08, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
    }

    private static void add(ItemAttributeModifierEvent e, Attribute attr, int slot, int kind, double value, AttributeModifier.Operation op) {
        e.addModifier(attr, new AttributeModifier(new UUID(0xA2B0L + slot, kind), "loe_class_armor", value, op));
    }

    @SubscribeEvent
    public void arrow(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow arrow)
                || !(arrow.getOwner() instanceof Player p)) return;
        int n = pieces(p, "archer");
        if (n == 0) return;
        arrow.setBaseDamage(arrow.getBaseDamage() * (1 + 0.1 * n));
        arrow.setDeltaMovement(arrow.getDeltaMovement().scale(1 + 0.08 * n));
    }

    @SubscribeEvent
    public void magic(LivingHurtEvent e) {
        if (e.getSource().is(DamageTypes.INDIRECT_MAGIC) && e.getSource().getEntity() instanceof Player p)
            e.setAmount(e.getAmount() * (1 + 0.15F * pieces(p, "mage")));
    }
}
