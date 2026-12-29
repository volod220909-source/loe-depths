package com.loedepths;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Depths.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class Client {
    public static final KeyMapping TREE = new KeyMapping("key.loe_depths.tree", GLFW.GLFW_KEY_N, "key.categories.loe_depths");

    private static ResourceLocation tex(String name) { return new ResourceLocation(Depths.ID, "textures/entity/" + name + ".png"); }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) { e.register(TREE); }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            ItemProperties.register(Gear.HBOW.get(), new ResourceLocation("pull"), (s, l, who, seed) ->
                who == null || who.getUseItem() != s ? 0.0F : (s.getUseDuration() - who.getUseItemRemainingTicks()) / 20.0F);
            ItemProperties.register(Gear.HBOW.get(), new ResourceLocation("pulling"), (s, l, who, seed) ->
                who != null && who.isUsingItem() && who.getUseItem() == s ? 1.0F : 0.0F);
        });
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Mobs.HYDRA.get(), HydraRender::new);
        e.registerEntityRenderer(Mobs.KNIGHT.get(), KnightRender::new);
        e.registerEntityRenderer(Mobs.REAPER.get(), ReaperRender::new);
    }

    static class HydraRender extends SpiderRenderer<Mobs.Hydra> {
        HydraRender(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(Mobs.Hydra e) { return tex("hydra"); }
        @Override protected void scale(Mobs.Hydra e, PoseStack pose, float t) { pose.scale(1.6F, 1.6F, 1.6F); }
    }

    static class KnightRender extends ZombieRenderer {
        KnightRender(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(Zombie e) { return tex("ash_knight"); }
        @Override protected void scale(Zombie e, PoseStack pose, float t) { pose.scale(1.4F, 1.4F, 1.4F); }
    }

    static class ReaperRender extends WitherSkeletonRenderer {
        ReaperRender(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(AbstractSkeleton e) { return tex("reaper"); }
    }

    @Mod.EventBusSubscriber(modid = Depths.ID, value = Dist.CLIENT)
    public static class Keys {
        @SubscribeEvent
        public static void key(InputEvent.Key e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.screen == null && TREE.consumeClick()) mc.setScreen(new TreeScreen());
        }
    }

    static class TreeScreen extends Screen {
        private static final int[] COLORS = {0xFFE0453A, 0xFF45C95A, 0xFF4AD6E0, 0xFFB355E8, 0xFFE8B63C};
        private static final String[] BRANCH = {"power", "life", "agility", "blood", "guard"};
        private static final String[] NUM = {"I", "II", "III", "IV", "V", "★"};
        private int shown = -1, level = -1;

        TreeScreen() { super(Component.translatable("screen.loe_depths.title")); }

        private int x(int b) { return width / 2 - 170 + b * 70; }

        @Override
        protected void init() {
            shown = Tree.clientMask; level = Tree.clientLevel;
            for (int b = 0; b < 5; b++) {
                for (int s = 0; s < 6; s++) {
                    int node = b * 6 + s;
                    boolean owned = (shown & 1 << node) != 0;
                    Component label = Component.literal((owned ? "✔ " : "") + NUM[s]);
                    Component tip = Component.translatable("node.loe_depths." + BRANCH[b] + (s == 5 ? ".cap" : ""));
                    Button button = Button.builder(label, x -> Tree.NET.sendToServer(new Tree.Buy(node)))
                        .bounds(x(b), 52 + s * 30, 60, 20).tooltip(Tooltip.create(tip)).build();
                    button.active = Tree.canBuy(level, shown, node);
                    addRenderableWidget(button);
                }
            }
        }

        @Override
        public void tick() { if (shown != Tree.clientMask || level != Tree.clientLevel) rebuildWidgets(); }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partial) {
            renderBackground(g);
            g.drawCenteredString(font, title, width / 2, 8, 0xFFD75E);
            g.drawCenteredString(font, Component.translatable("screen.loe_depths.info", Tree.clientLevel,
                Tree.clientLevel - Integer.bitCount(Tree.clientMask), Tree.clientXp, Tree.xpNeeded(Tree.clientLevel)),
                width / 2, 22, 0xFFFFFF);
            for (int b = 0; b < 5; b++) {
                g.drawCenteredString(font, Component.translatable("branch.loe_depths." + BRANCH[b]), x(b) + 30, 38, COLORS[b]);
                for (int s = 0; s < 6; s++) {
                    boolean owned = (Tree.clientMask & 1 << (b * 6 + s)) != 0;
                    if (s > 0) g.fill(x(b) + 28, 42 + s * 30, x(b) + 32, 52 + s * 30, owned ? COLORS[b] : 0xFF555555);
                    if (owned) g.fill(x(b) - 2, 50 + s * 30, x(b) + 62, 74 + s * 30, COLORS[b]);
                }
            }
            super.render(g, mx, my, partial);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
