package com.loedepths;

import java.util.function.Supplier;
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

/** Mastery tree: 5 branches, 6 nodes each. Bit = branch * 6 + step. */
public class Tree {
    public static final int MAX_LEVEL = 30;
    private static final String KEY = "loe_depths";
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Depths.ID, "main"), () -> "1", "1"::equals, "1"::equals);
    public static int clientLevel, clientXp, clientMask;

    public record Sync(int level, int xp, int mask) {
        static void encode(Sync s, FriendlyByteBuf b) { b.writeInt(s.level); b.writeInt(s.xp); b.writeInt(s.mask); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readInt(), b.readInt(), b.readInt()); }
        static void handle(Sync s, Supplier<NetworkEvent.Context> ctx) {
            clientLevel = s.level; clientXp = s.xp; clientMask = s.mask;
            ctx.get().setPacketHandled(true);
        }
    }

    public record Buy(int node) {
        static void encode(Buy m, FriendlyByteBuf b) { b.writeInt(m.node); }
        static Buy decode(FriendlyByteBuf b) { return new Buy(b.readInt()); }
        static void handle(Buy m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            ctx.get().setPacketHandled(true);
            if (p == null || m.node < 0 || m.node >= 30) return;
            CompoundTag t = data(p);
            int mask = t.getInt("Mask");
            if (!canBuy(t.getInt("Level"), mask, m.node)) return;
            t.putInt("Mask", mask | 1 << m.node);
            sync(p);
        }
    }

    public static void register() {
        NET.messageBuilder(Sync.class, 0).encoder(Sync::encode).decoder(Sync::decode).consumerMainThread(Sync::handle).add();
        NET.messageBuilder(Buy.class, 1).encoder(Buy::encode).decoder(Buy::decode).consumerMainThread(Buy::handle).add();
    }

    public static boolean canBuy(int level, int mask, int node) {
        return level > Integer.bitCount(mask) && (mask & 1 << node) == 0 && (node % 6 == 0 || (mask & 1 << (node - 1)) != 0);
    }

    public static int xpNeeded(int level) { return 60 + level * 25; }

    private static CompoundTag data(Player p) {
        CompoundTag t = p.getPersistentData().getCompound(KEY);
        p.getPersistentData().put(KEY, t);
        return t;
    }

    public static int count(Player p, int branch) { return Integer.bitCount(data(p).getInt("Mask") >> (branch * 6) & 63); }
    public static boolean has(Player p, int branch, int step) { return (data(p).getInt("Mask") & 1 << (branch * 6 + step)) != 0; }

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
        NET.send(PacketDistributor.PLAYER.with(() -> p), new Sync(t.getInt("Level"), t.getInt("Xp"), t.getInt("Mask")));
    }

    public static void copy(Player from, Player to) { to.getPersistentData().put(KEY, data(from).copy()); }
}
