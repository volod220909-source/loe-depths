package com.loedepths;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Shared look: dark panels, gold frames, icon slots. */
public class Ui {
    public static final int GOLD = 0xFFD4A744, TEXT = 0xFFF4E9CF, MUTED = 0xFF9A8F7C;

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF0B0809);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, GOLD);
        g.fillGradient(x, y, x + w, y + h, 0xF4261D2B, 0xF4120E15);
        for (int cx : new int[]{x - 3, x + w - 2})
            for (int cy : new int[]{y - 3, y + h - 2}) {
                g.fill(cx, cy, cx + 5, cy + 5, GOLD);
                g.fill(cx + 1, cy + 1, cx + 4, cy + 4, 0xFF7A1F2B);
            }
    }

    public static void bar(GuiGraphics g, int x, int y, int w, float part, int top, int bottom, String text) {
        g.fill(x - 1, y - 1, x + w + 1, y + 10, 0xFF8C6F33);
        g.fill(x, y, x + w, y + 9, 0xFF17121A);
        int filled = (int) (w * Math.max(0, Math.min(1, part)));
        g.fillGradient(x, y, x + filled, y + 9, top, bottom);
        g.fill(x, y, x + filled, y + 1, 0x55FFFFFF);
        g.drawCenteredString(Minecraft.getInstance().font, text, x + w / 2, y + 1, 0xFFFFFF);
    }

    public static Item icon(String key) {
        return switch (key) {
            case "warrior", "DMG" -> Items.IRON_SWORD;
            case "mage", "MAGIC" -> Items.BLAZE_ROD;
            case "archer", "ARROW" -> Items.BOW;
            case "assassin" -> Items.ENDER_EYE;
            case "HP", "hp" -> Items.GOLDEN_APPLE;
            case "ARMOR" -> Items.IRON_CHESTPLATE;
            case "SPEED" -> Items.SUGAR;
            case "ATKSPD" -> Items.GOLDEN_SWORD;
            case "LEECH" -> Items.REDSTONE;
            case "CRIT", "dmg" -> Items.DIAMOND_SWORD;
            case "MANA" -> Items.LAPIS_LAZULI;
            case "MREGEN" -> Items.AMETHYST_SHARD;
            case "STAMINA" -> Items.RABBIT_FOOT;
            case "SREGEN" -> Items.FEATHER;
            case "KILLHEAL" -> Items.SKELETON_SKULL;
            case "REFLECT" -> Items.SHIELD;
            case "REGEN" -> Items.GHAST_TEAR;
            case "NOFALL" -> Items.PHANTOM_MEMBRANE;
            case "POISON" -> Items.SPIDER_EYE;
            case "BURN" -> Items.BLAZE_POWDER;
            default -> Items.NETHER_STAR;
        };
    }

    public static class Slot extends AbstractButton {
        private final ItemStack icon;
        private final boolean owned, open;
        private final String badge;
        private final int color;
        private final Runnable action;

        public Slot(int x, int y, int size, Item icon, boolean owned, boolean open, String badge, int color,
                    Component tip, Runnable action) {
            super(x, y, size, size, Component.empty());
            this.icon = new ItemStack(icon);
            this.owned = owned;
            this.open = open;
            this.badge = badge;
            this.color = color;
            this.action = action;
            this.active = open;
            setTooltip(Tooltip.create(tip));
        }

        @Override public void onPress() { action.run(); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY(), s = width;
            g.fill(x - 1, y - 1, x + s + 1, y + s + 1, isHovered ? 0xFFFFFFFF : owned ? color : open ? GOLD : 0xFF4A424F);
            g.fill(x + 1, y + 1, x + s - 1, y + s - 1, owned ? (color & 0xFFFFFF) | 0xFF000000 : 0xFF1C1620);
            g.fill(x + 3, y + 3, x + s - 3, y + s - 3, 0xFF1C1620);
            g.renderItem(icon, x + (s - 16) / 2, y + (s - 16) / 2);
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            if (!owned && !open) g.fill(x + 1, y + 1, x + s - 1, y + s - 1, 0xA0000000);
            g.drawString(Minecraft.getInstance().font, badge, x + s - 6, y + s - 7, owned ? 0x7CFF6B : 0xFFFFFF);
            g.pose().popPose();
        }
    }
}
