package com.loedepths;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class Hud {
    private static void bar(GuiGraphics g, int x, int y, float value, float max, int color, String name) {
        g.fill(x - 1, y - 1, x + 87, y + 10, 0xFF101010);
        g.fill(x, y, x + 86, y + 9, 0xFF303030);
        g.fill(x, y, x + (int) (86 * Math.max(0, Math.min(1, value / Math.max(1, max)))), y + 9, color);
        g.drawCenteredString(Minecraft.getInstance().font, name + " " + (int) Math.ceil(value) + "/" + (int) max, x + 43, y + 1, 0xFFFFFF);
    }

    @Mod.EventBusSubscriber(modid = Depths.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Register {
        @SubscribeEvent
        public static void overlay(RegisterGuiOverlaysEvent e) {
            e.registerBelow(VanillaGuiOverlay.AIR_LEVEL.id(), "bars", (gui, g, partial, w, h) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.options.hideGui || mc.player == null || !gui.shouldDrawSurvivalElements()) return;
                int left = w / 2 - 90, right = w / 2 + 4, y = h - 39;
                bar(g, left, y, mc.player.getHealth(), mc.player.getMaxHealth(), 0xFFC0302B, "HP");
                bar(g, left, y - 12, Stats.clientMana, Stats.clientMaxMana, 0xFF2F62D8, "MP");
                bar(g, right, y, mc.player.getFoodData().getFoodLevel(), 20, 0xFFB5752A, "Їжа");
                bar(g, right, y - 12, Stats.clientStamina, Stats.clientMaxStamina, 0xFF2E9E4A, "Сила");
                g.drawString(mc.font, "Броня " + mc.player.getArmorValue(), left, y - 23, 0xC8D0DC);
                gui.leftHeight += 36;
                gui.rightHeight += 26;
            });
        }
    }

    @Mod.EventBusSubscriber(modid = Depths.ID, value = Dist.CLIENT)
    public static class Hide {
        @SubscribeEvent
        public static void vanilla(RenderGuiOverlayEvent.Pre e) {
            var id = e.getOverlay().id();
            if (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id()) || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id())
                    || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id())) e.setCanceled(true);
        }
    }
}
