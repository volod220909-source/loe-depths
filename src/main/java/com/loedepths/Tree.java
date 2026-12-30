package com.loedepths;

import java.util.function.Supplier;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Class mastery tree. Node 0 is the root, node 1 + branch * 6 + step continues a branch. */
public class Tree {
    public static final int MAX_LEVEL = 30;
    private static final String KEY = "loe_depths";
    private static final int[] COST = {1, 1, 1, 2, 2, 3};
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Depths.ID, "main"), () -> "2", "2"::equals, "2"::equals);
    public static int clientLevel, clientXp, clientMask;
    public static String clientClass = "";
    private static final Map<String, String[]> BRANCHES = Map.of(
        "warrior", new String[]{"Берсерк:DMG2 DMG2 LEECH5 ATKSPD15 CRIT15 KILLHEAL8", "Вартовий:ARMOR3 HP4 ARMOR3 HP6 REFLECT30 REGEN1", "Велетень:STAMINA25 SREGEN8 HP4 STAMINA50 DMG3 NOFALL1"},
        "archer", new String[]{"Снайпер:ARROW10 ARROW10 CRIT10 ARROW15 CRIT15 ARROW30", "Слідопит:SPEED6 STAMINA25 SPEED6 SREGEN10 HP4 NOFALL1", "Мисливець:HP4 POISON15 LEECH4 BURN25 KILLHEAL6 POISON30"},
        "assassin", new String[]{"Клинок:DMG2 CRIT10 ATKSPD20 CRIT15 DMG3 CRIT25", "Отрута:POISON10 LEECH4 POISON15 LEECH5 KILLHEAL6 POISON35", "Тінь:SPEED6 STAMINA30 SPEED8 SREGEN10 HP4 NOFALL1"},
        "mage", new String[]{"Полум’я:MAGIC10 BURN20 MAGIC15 BURN30 CRIT15 MAGIC40", "Мудрість:MANA30 MREGEN2 MANA40 MREGEN3 MANA50 MREGEN6", "Оберіг:HP4 ARMOR2 HP4 ARMOR3 REFLECT25 REGEN1"});

    public record Sync(int level, int xp, int mask, String cls) {
        static void encode(Sync s, FriendlyByteBuf b) { b.writeInt(s.level); b.writeInt(s.xp); b.writeInt(s.mask); b.writeUtf(s.cls); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readInt(), b.readInt(), b.readInt(), b.readUtf()); }
        static void handle(Sync s, Supplier<NetworkEvent.Context> ctx) {
            clientLevel = s.level; clientXp = s.xp; clientMask = s.mask; clientClass = s.cls;
            ctx.get().setPacketHandled(true);
        }
    }

    public record Buy(int node) {
        static void encode(Buy m, FriendlyByteBuf b) { b.writeInt(m.node); }
        static Buy decode(FriendlyByteBuf b) { return new Buy(b.readInt()); }
        static void handle(Buy m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            ctx.get().setPacketHandled(true);
            if (p == null || m.node < 0 || m.node > 18 || branches(cls(p)) == null) return;
            CompoundTag t = data(p);
            int mask = t.getInt("Tree");
            if (!canBuy(t.getInt("Level"), mask, m.node)) return;
            t.putInt("Tree", mask | 1 << m.node);
            sync(p);
        }
    }

    public static void register() {
        NET.messageBuilder(Sync.class, 0).encoder(Sync::encode).decoder(Sync::decode).consumerMainThread(Sync::handle).add();
        NET.messageBuilder(Buy.class, 1).encoder(Buy::encode).decoder(Buy::decode).consumerMainThread(Buy::handle).add();
    }

    public static String cls(Player p) { return p.getPersistentData().getCompound("LegendsOfEternity").getString("Class"); }
    public static String[] branches(String cls) { return BRANCHES.get(cls); }
    public static int cost(int node) { return node == 0 ? 1 : COST[(node - 1) % 6]; }

    public static int free(int level, int mask) {
        for (int n = 0; n <= 18; n++) if ((mask & 1 << n) != 0) level -= cost(n);
        return level;
    }

    public static boolean canBuy(int level, int mask, int node) {
        int previous = node == 0 ? -1 : (node - 1) % 6 == 0 ? 0 : node - 1;
        return (mask & 1 << node) == 0 && free(level, mask) >= cost(node) && (previous < 0 || (mask & 1 << previous) != 0);
    }

    /** Stat name and amount of a node, for example {"DMG", "2"}. The root gives health. */
    public static String[] node(String cls, int node) {
        if (node == 0) return new String[]{"HP", "4"};
        String list = branches(cls)[(node - 1) / 6].split(":")[1];
        String entry = list.split(" ")[(node - 1) % 6];
        return new String[]{entry.replaceAll("[0-9]", ""), entry.replaceAll("[^0-9]", "")};
    }

    public static int sum(Player p, String stat) {
        String cls = cls(p);
        if (branches(cls) == null) return 0;
        int mask = data(p).getInt("Tree"), total = 0;
        for (int n = 0; n <= 18; n++)
            if ((mask & 1 << n) != 0 && node(cls, n)[0].equals(stat)) total += Integer.parseInt(node(cls, n)[1]);
        return total;
    }

    public static int xpNeeded(int level) { return 60 + level * 25; }
    private static CompoundTag data(Player p) {
        CompoundTag t = p.getPersistentData().getCompound(KEY);
        p.getPersistentData().put(KEY, t);
        return t;
    }

    public static void addXp(ServerPlayer p, int amount) {
        CompoundTag t = data(p);
        int level = t.getInt("Level"), xp = t.getInt("Xp") + amount;
        while (level < MAX_LEVEL && xp >= xpNeeded(level)) {
            xp -= xpNeeded(level);
            level++;
            p.sendSystemMessage(Component.translatable("msg.loe_depths.level", level));
        }
        t.putInt("Level", level);
        t.putInt("Xp", level >= MAX_LEVEL ? 0 : xp);
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        CompoundTag t = data(p);
        NET.send(PacketDistributor.PLAYER.with(() -> p), new Sync(t.getInt("Level"), t.getInt("Xp"), t.getInt("Tree"), cls(p)));
    }

    public static void copy(Player from, Player to) { to.getPersistentData().put(KEY, data(from).copy()); }
}
