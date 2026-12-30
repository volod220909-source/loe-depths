package com.loedepths;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Depths.ID)
public class Depths {
    public static final String ID = "loe_depths";

    public Depths() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Mobs.TYPES.register(bus);
        Gear.ITEMS.register(bus);
        Gear.TABS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::spawns);
        Tree.register();
        Stats.register();
        MinecraftForge.EVENT_BUS.register(new Stats());
        MinecraftForge.EVENT_BUS.register(new Effects());
    }

    private void attributes(EntityAttributeCreationEvent e) {
        e.put(Mobs.HYDRA.get(), Spider.createAttributes().add(Attributes.MAX_HEALTH, 320)
            .add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.6).build());
        e.put(Mobs.KNIGHT.get(), Zombie.createAttributes().add(Attributes.MAX_HEALTH, 500)
            .add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.ARMOR, 16).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).build());
        e.put(Mobs.REAPER.get(), AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 380)
            .add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.32).build());
    }

    private void spawns(SpawnPlacementRegisterEvent e) {
        e.register(Mobs.HYDRA.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        e.register(Mobs.KNIGHT.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        e.register(Mobs.REAPER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
