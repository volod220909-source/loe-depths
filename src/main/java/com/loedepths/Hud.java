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
    @Mod.EventBusSubscriber(modid = Depths.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Register {
        @SubscribeEvent
        public static void overlay(RegisterGuiOverlaysEvent e) {
            e.registerBelow(VanillaGuiOverlay.AIR_LEVEL.id(), "bars", (gui, g, partial, w, h) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.options.hideGui || mc.player == null || !gui.shouldDrawSurvivalElements()) return;
                int left = w / 2 - 90, right = w / 2 + 4, y = h - 39;
                Ui.panel(g, left - 2, y - 14, 90, 25);
                Ui.panel(g, right - 2, y - 14, 90, 25);
                float hp = mc.player.getHealth(), max = mc.player.getMaxHealth();
                int food = mc.player.getFoodData().getFoodLevel();
                Ui.bar(g, left, y, 86, hp / max, 0xFFF0524A, 0xFF8E1B1B, "❤ " + (int) Math.ceil(hp) + "/" + (int) max);
                Ui.bar(g, left, y - 12, 86, Stats.clientMana / Math.max(1, Stats.clientMaxMana), 0xFF5C9BFF, 0xFF1F3C9E,
                    "✦ " + (int) Stats.clientMana + "/" + Stats.clientMaxMana);
                Ui.bar(g, right, y, 86, food / 20F, 0xFFE0A14A, 0xFF7A4A15, "Їжа " + food + "/20");
                Ui.bar(g, right, y - 12, 86, Stats.clientStamina / Math.max(1, Stats.clientMaxStamina), 0xFF6BE08A, 0xFF1F7A3E,
                    "⚡ " + (int) Stats.clientStamina + "/" + Stats.clientMaxStamina);
                g.drawString(mc.font, "🛡 " + mc.player.getArmorValue(), left, y - 26, 0xC8D0DC);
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
