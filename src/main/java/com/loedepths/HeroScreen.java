package com.loedepths;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Replaces the base mod's hero menu. Talks to it by reflection, so no compile dependency is needed. */
public class HeroScreen extends Screen {
    private static final String[] NODES = {"passive", "a1", "a2", "a3", "a4", "hp", "dmg"};
    private CompoundTag seen;

    public HeroScreen() { super(Component.translatable("screen.loe_depths.hero")); }

    private static CompoundTag data() {
        try {
            return (CompoundTag) Class.forName("com.legendsofeternity.network.ClientData").getField("tag").get(null);
        } catch (ReflectiveOperationException e) {
            return new CompoundTag();
        }
    }

    private static void send(String action) {
        try {
            Class.forName("com.legendsofeternity.network.LoeNetwork").getMethod("toServer", String.class).invoke(null, action);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Legends of Eternity is missing", e);
        }
    }

    private static String cls(CompoundTag t) { return t.getString("Class").isEmpty() ? "none" : t.getString("Class"); }
    private int left() { return width / 2 - 170; }

    @Override
    protected void init() {
        seen = data();
        String cls = cls(seen);
        int x = left();
        if (cls.equals("none")) {
            String[] classes = {"warrior", "mage", "archer", "assassin"};
            for (int i = 0; i < 4; i++) {
                String c = classes[i];
                addRenderableWidget(new Ui.Slot(x + 30 + i * 80, 80, 40, Ui.icon(c), false, true, "", Ui.GOLD,
                    Component.translatable("class.loe." + c + ".desc"), () -> send("choose:" + c)));
            }
            return;
        }
        for (int i = 0; i < NODES.length; i++) {
            String node = NODES[i];
            int rank = seen.getInt("r_" + node);
            boolean unlocked = i == 0 || i >= 5 || seen.getInt("r_" + NODES[i - 1]) > 0;
            boolean open = unlocked && rank < 5 && seen.getInt("SkillPoints") > 0;
            String key = i < 5 ? cls + "." + node : node;
            Component tip = Component.translatable("skill.loe." + key).append(" " + rank + "/5\n")
                .append(Component.translatable("skill.loe." + key + ".desc"));
            int px = i < 5 ? x + 32 + i * 62 : x + 94 + (i - 5) * 124;
            int py = i < 5 ? 78 : 130;
            addRenderableWidget(new Ui.Slot(px, py, 28, Ui.icon(i == 0 ? cls : i >= 5 ? node : "skill" + i), rank > 0, open,
                rank > 0 ? String.valueOf(rank) : "", i < 5 ? 0xFF4AD6E0 : 0xFFE0453A, tip, () -> send("buy:" + node)));
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.loe_depths.title"),
            b -> Client.openTree()).bounds(x + 20, 186, 140, 20).build());
        if (seen.getInt("Level") >= 50)
            addRenderableWidget(Button.builder(Component.translatable("screen.loe.prestige"),
                b -> send("prestige:now")).bounds(x + 180, 186, 140, 20).build());
    }

    @Override
    public void tick() { if (seen != data()) rebuildWidgets(); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = left(), cx = width / 2;
        Ui.panel(g, x, 12, 340, 204);
        g.drawCenteredString(font, title, cx, 19, Ui.GOLD);
        g.fill(x + 20, 30, x + 320, 31, 0x80D4A744);
        String cls = cls(seen);
        if (cls.equals("none")) {
            g.drawCenteredString(font, Component.translatable("screen.loe_depths.pick"), cx, 50, Ui.TEXT);
            String[] classes = {"warrior", "mage", "archer", "assassin"};
            for (int i = 0; i < 4; i++)
                g.drawCenteredString(font, Component.translatable("class.loe." + classes[i]), x + 50 + i * 80, 128, Ui.TEXT);
        } else {
            int level = seen.getInt("Level"), need = 100 + (level - 1) * 35;
            g.renderItem(new ItemStack(Ui.icon(cls)), x + 14, 36);
            g.drawString(font, Component.translatable("class.loe." + cls), x + 36, 36, Ui.TEXT);
            g.drawString(font, Component.translatable("screen.loe_depths.stats", level, seen.getInt("SkillPoints"),
                seen.getInt("Prestige")), x + 36, 47, Ui.MUTED);
            Ui.bar(g, x + 20, 62, 300, seen.getInt("Xp") / (float) need, 0xFF8CFF6B, 0xFF2E8A2E, "XP " + seen.getInt("Xp") + "/" + need);
            for (int i = 0; i < 4; i++)
                g.fill(x + 60 + i * 62, 91, x + 94 + i * 62, 93, seen.getInt("r_" + NODES[i]) > 0 ? 0xFF4AD6E0 : 0xFF4A424F);
            g.drawCenteredString(font, Component.translatable("skill.loe.hp"), x + 108, 162, Ui.MUTED);
            g.drawCenteredString(font, Component.translatable("skill.loe.dmg"), x + 232, 162, Ui.MUTED);
        }
        super.render(g, mx, my, partial);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Mod.EventBusSubscriber(modid = Depths.ID, value = Dist.CLIENT)
    public static class Replace {
        @SubscribeEvent
        public static void opening(ScreenEvent.Opening e) {
            if (e.getNewScreen() != null && e.getNewScreen().getClass().getName().equals("com.legendsofeternity.client.LoeScreen"))
                e.setNewScreen(new HeroScreen());
        }
    }
}
