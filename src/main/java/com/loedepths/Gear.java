package com.loedepths;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class Gear {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Depths.ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Depths.ID);
    private static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    public static final RegistryObject<Item> FANG = add("hydra_fang", () -> new Blade("hydra_fang", 3, -1.4F));
    public static final RegistryObject<Item> HBOW = add("hydra_bow", () -> new HydraBow());
    public static final RegistryObject<Item> CLAYMORE = add("ash_claymore", () -> new Blade("ash_claymore", 8, -3.0F));
    public static final RegistryObject<Item> SPEAR = add("storm_spear", () -> new Blade("storm_spear", 5, -2.6F));
    public static final RegistryObject<Item> SCYTHE = add("reaper_scythe", () -> new Blade("reaper_scythe", 6, -2.8F));
    public static final RegistryObject<Item> VOID = add("void_blade", () -> new VoidBlade());
    public static final List<RegistryObject<Item>> HYDRA_WEAPONS = List.of(FANG, HBOW);
    public static final List<RegistryObject<Item>> ASH_WEAPONS = List.of(CLAYMORE, SPEAR);
    public static final List<RegistryObject<Item>> REAPER_WEAPONS = List.of(SCYTHE, VOID);
    public static final List<RegistryObject<Item>> HYDRA_ARMOR = set(Mat.HYDRA);
    public static final List<RegistryObject<Item>> ASH_ARMOR = set(Mat.ASH);
    public static final List<RegistryObject<Item>> REAPER_ARMOR = set(Mat.REAPER);

    static {
        add("hydra_spawn_egg", () -> new ForgeSpawnEggItem(Mobs.HYDRA, 0x2f6b3a, 0xb6ff4a, new Item.Properties()));
        add("ash_knight_spawn_egg", () -> new ForgeSpawnEggItem(Mobs.KNIGHT, 0x3a3030, 0xff7a20, new Item.Properties()));
        add("reaper_spawn_egg", () -> new ForgeSpawnEggItem(Mobs.REAPER, 0x1a1026, 0xc060ff, new Item.Properties()));
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.loe_depths"))
            .icon(() -> new ItemStack(FANG.get()))
            .displayItems((p, out) -> ALL.forEach(i -> out.accept(i.get()))).build());
    }

    private static RegistryObject<Item> add(String id, Supplier<Item> make) {
        RegistryObject<Item> item = ITEMS.register(id, make);
        ALL.add(item);
        return item;
    }

    private static List<RegistryObject<Item>> set(Mat m) {
        List<RegistryObject<Item>> out = new ArrayList<>();
        for (ArmorItem.Type t : ArmorItem.Type.values())
            out.add(add(m.id + "_" + t.getName(), () -> new Armor(m, t)));
        return out;
    }

    private static Item.Properties rare() { return new Item.Properties().rarity(Rarity.EPIC).fireResistant(); }

    public static class Blade extends SwordItem {
        private final String id;
        Blade(String id, int damage, float speed) { super(Tiers.NETHERITE, damage, speed, rare()); this.id = id; }
        @Override
        public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.translatable("tip.loe_depths." + id));
        }
    }

    public static class VoidBlade extends Blade {
        VoidBlade() { super("void_blade", 5, -2.2F); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) {
                if (!Stats.spend(sp, 30, 50)) return InteractionResultHolder.fail(stack);
                Vec3 look = p.getLookAngle();
                for (int d = 10; d > 0; d--) {
                    Vec3 move = look.scale(d);
                    if (level.noCollision(p, p.getBoundingBox().move(move))) {
                        p.teleportTo(p.getX() + move.x, p.getY() + move.y, p.getZ() + move.z);
                        p.fallDistance = 0;
                        p.getCooldowns().addCooldown(this, 60);
                        break;
                    }
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    public static class HydraBow extends BowItem {
        HydraBow() { super(rare().durability(1200)); }
        @Override
        public AbstractArrow customArrow(AbstractArrow arrow) {
            arrow.setBaseDamage(arrow.getBaseDamage() + 2);
            arrow.addTag("loe_hydra");
            return arrow;
        }
        @Override
        public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.translatable("tip.loe_depths.hydra_bow"));
        }
    }

    public enum Mat implements ArmorMaterial {
        HYDRA("hydra"), ASH("ash"), REAPER("reaper");
        final String id;
        Mat(String id) { this.id = id; }
        public int getDurabilityForType(ArmorItem.Type t) { return 600; }
        public int getDefenseForType(ArmorItem.Type t) {
            return switch (t) { case HELMET, BOOTS -> 3; case CHESTPLATE -> 8; case LEGGINGS -> 6; };
        }
        public int getEnchantmentValue() { return 20; }
        public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        public Ingredient getRepairIngredient() { return Ingredient.of(Items.NETHERITE_INGOT); }
        public String getName() { return Depths.ID + ":" + id; }
        public float getToughness() { return 3; }
        public float getKnockbackResistance() { return 0.1F; }
    }

    public static class Armor extends ArmorItem {
        private final Mat mat;
        Armor(Mat mat, ArmorItem.Type type) { super(mat, type, rare()); this.mat = mat; }
        @Override
        public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
            tip.add(Component.translatable("tip.loe_depths.set_" + mat.id));
        }
    }

    public static boolean fullSet(Player p, Mat mat) {
        int count = 0;
        for (ItemStack s : p.getArmorSlots())
            if (s.getItem() instanceof Armor a && a.mat == mat) count++;
        return count == 4;
    }
}
