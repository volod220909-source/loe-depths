package com.loedepths;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class Mobs {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Depths.ID);
    public static final RegistryObject<EntityType<Hydra>> HYDRA = TYPES.register("hydra",
        () -> EntityType.Builder.of(Hydra::new, MobCategory.MONSTER).sized(2.0F, 1.3F).build("hydra"));
    public static final RegistryObject<EntityType<Knight>> KNIGHT = TYPES.register("ash_knight",
        () -> EntityType.Builder.of(Knight::new, MobCategory.MONSTER).sized(0.9F, 2.7F).fireImmune().build("ash_knight"));
    public static final RegistryObject<EntityType<Reaper>> REAPER = TYPES.register("reaper",
        () -> EntityType.Builder.of(Reaper::new, MobCategory.MONSTER).sized(0.8F, 2.4F).fireImmune().build("reaper"));

    private static ItemStack random(Entity e, java.util.List<RegistryObject<net.minecraft.world.item.Item>> list) {
        return new ItemStack(list.get(e.level().random.nextInt(list.size())).get());
    }

    public static class Hydra extends Spider {
        public Hydra(EntityType<? extends Hydra> type, Level level) { super(type, level); xpReward = 60; }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit && target instanceof LivingEntity t) {
                t.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
                heal(6);
            }
            return hit;
        }

        @Override
        protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
            super.dropCustomDeathLoot(source, looting, byPlayer);
            spawnAtLocation(random(this, Gear.HYDRA_ARMOR));
            if (random.nextFloat() < 0.35F) spawnAtLocation(random(this, Gear.HYDRA_WEAPONS));
        }
    }

    public static class Knight extends Zombie {
        public Knight(EntityType<? extends Knight> type, Level level) { super(type, level); xpReward = 80; }
        @Override protected boolean isSunSensitive() { return false; }
        @Override protected boolean convertsInWater() { return false; }
        @Override public void setBaby(boolean baby) { }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit) target.setSecondsOnFire(5);
            return hit;
        }

        @Override
        protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
            super.dropCustomDeathLoot(source, looting, byPlayer);
            spawnAtLocation(random(this, Gear.ASH_ARMOR));
            if (random.nextFloat() < 0.35F) spawnAtLocation(random(this, Gear.ASH_WEAPONS));
        }
    }

    public static class Reaper extends WitherSkeleton {
        public Reaper(EntityType<? extends Reaper> type, Level level) { super(type, level); xpReward = 90; }
        @Override protected boolean isSunBurnTick() { return false; }

        @Override
        public void aiStep() {
            super.aiStep();
            LivingEntity t = getTarget();
            // every 6 seconds jumps behind the target
            if (!level().isClientSide && t != null && tickCount % 120 == 0 && distanceToSqr(t) > 9)
                randomTeleport(t.getX() - t.getLookAngle().x * 2, t.getY(), t.getZ() - t.getLookAngle().z * 2, true);
        }

        @Override
        protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
            super.dropCustomDeathLoot(source, looting, byPlayer);
            spawnAtLocation(random(this, Gear.REAPER_ARMOR));
            if (random.nextFloat() < 0.35F) spawnAtLocation(random(this, Gear.REAPER_WEAPONS));
        }
    }
}
