package com.loedepths;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.ZombieModel;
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
        HydraRender(EntityRendererProvider.Context c) { super(c);
            addLayer(new EyesLayer<Mobs.Hydra, SpiderModel<Mobs.Hydra>>(this) {
                @Override public RenderType renderType() { return RenderType.eyes(tex("hydra_glow")); }
            });
        }
        @Override public ResourceLocation getTextureLocation(Mobs.Hydra e) { return tex("hydra"); }
        @Override protected void scale(Mobs.Hydra e, PoseStack pose, float t) { pose.scale(1.6F, 1.6F, 1.6F); }
    }

    static class KnightRender extends ZombieRenderer {
        KnightRender(EntityRendererProvider.Context c) { super(c);
            addLayer(new EyesLayer<Zombie, ZombieModel<Zombie>>(this) {
                @Override public RenderType renderType() { return RenderType.eyes(tex("ash_knight_glow")); }
            });
        }
        @Override public ResourceLocation getTextureLocation(Zombie e) { return tex("ash_knight"); }
        @Override protected void scale(Zombie e, PoseStack pose, float t) { pose.scale(1.4F, 1.4F, 1.4F); }
    }

    static class ReaperRender extends WitherSkeletonRenderer {
        ReaperRender(EntityRendererProvider.Context c) { super(c);
            addLayer(new EyesLayer<AbstractSkeleton, SkeletonModel<AbstractSkeleton>>(this) {
                @Override public RenderType renderType() { return RenderType.eyes(tex("reaper_glow")); }
            });
        }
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
        private static final int[] COLORS = {0xFFE0453A, 0xFF4AD6E0, 0xFF45C95A};
        private String state = "";

        TreeScreen() { super(Component.translatable("screen.loe_depths.title")); }

        private static String state() { return Tree.clientClass + Tree.clientMask + ":" + Tree.clientLevel; }
        private int cx(int node) { return node == 0 ? width / 2 : width / 2 + ((node - 1) / 6 - 1) * 110; }
        private int cy(int node) { return node == 0 ? 42 : 80 + (node - 1) % 6 * 25; }

        @Override
        protected void init() {
            state = state();
            String cls = Tree.clientClass;
            if (Tree.branches(cls) == null) return;
            for (int n = 0; n <= 18; n++) {
                int node = n;
                boolean owned = (Tree.clientMask & 1 << n) != 0;
                String[] info = Tree.node(cls, n);
                Component name = Component.translatable("stat.loe_depths." + info[0], info[1]);
                Button b = Button.builder(Component.literal(owned ? "✔" : String.valueOf(Tree.cost(n))),
                        x -> Tree.NET.sendToServer(new Tree.Buy(node)))
                    .bounds(cx(n) - 11, cy(n) - 10, 22, 20)
                    .tooltip(Tooltip.create(name)).build();
                b.active = Tree.canBuy(Tree.clientLevel, Tree.clientMask, n);
                addRenderableWidget(b);
            }
        }

        @Override
        public void tick() { if (!state.equals(state())) rebuildWidgets(); }

        // elbow line from a parent node to its child, coloured when the child is learned
        private void link(GuiGraphics g, int from, int to, int color) {
            int c = (Tree.clientMask & 1 << to) != 0 ? color : 0xFF555555;
            int mid = from == 0 ? 62 : cy(from);
            g.fill(cx(from) - 1, cy(from), cx(from) + 1, mid, c);
            g.fill(Math.min(cx(from), cx(to)) - 1, mid - 1, Math.max(cx(from), cx(to)) + 1, mid + 1, c);
            g.fill(cx(to) - 1, mid, cx(to) + 1, cy(to), c);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partial) {
            renderBackground(g);
            g.drawCenteredString(font, title, width / 2, 6, 0xFFD75E);
            String cls = Tree.clientClass;
            if (Tree.branches(cls) == null) {
                g.drawCenteredString(font, Component.translatable("screen.loe_depths.noclass"), width / 2, 60, 0xFFFFFF);
                return;
            }
            g.drawCenteredString(font, Component.translatable("screen.loe_depths.info", Tree.clientLevel,
                Tree.free(Tree.clientLevel, Tree.clientMask), Tree.clientXp, Tree.xpNeeded(Tree.clientLevel)),
                width / 2, 18, 0xFFFFFF);
            for (int b = 0; b < 3; b++) {
                int first = 1 + b * 6;
                link(g, 0, first, COLORS[b]);
                for (int step = 1; step < 6; step++) link(g, first + step - 1, first + step, COLORS[b]);
                g.drawString(font, Tree.branches(cls)[b].split(":")[0], cx(first) + 16, cy(first) - 4, COLORS[b]);
            }
            for (int n = 0; n <= 18; n++)
                if ((Tree.clientMask & 1 << n) != 0)
                    g.fill(cx(n) - 13, cy(n) - 12, cx(n) + 13, cy(n) + 12, n == 0 ? 0xFFFFD75E : COLORS[(n - 1) / 6]);
            super.render(g, mx, my, partial);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
