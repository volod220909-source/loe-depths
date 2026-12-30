package com.loedepths;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.Vec3;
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

    private static void minion(ServerLevel world, EntityType<? extends Mob> type, LivingEntity target) {
        Mob mob = type.create(world);
        if (mob == null) return;
        mob.moveTo(target.getX() + world.random.nextInt(7) - 3, target.getY() + 1, target.getZ() + world.random.nextInt(7) - 3);
        mob.setTarget(target);
        world.addFreshEntity(mob);
    }

    private static ItemStack random(Entity e, java.util.List<RegistryObject<net.minecraft.world.item.Item>> list) {
        return new ItemStack(list.get(e.level().random.nextInt(list.size())).get());
    }

    public static class Hydra extends Spider {
        public Hydra(EntityType<? extends Hydra> type, Level level) { super(type, level); xpReward = 200; }
        private int heads;
        private boolean slam;

        @Override
        public boolean hurt(DamageSource source, float amount) { return super.hurt(source, Math.min(25, amount)); }


        private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.loe_depths.hydra"),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
        @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
        @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            bar.setProgress(getHealth() / getMaxHealth());
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive()) return;
            ServerLevel world = (ServerLevel) level();
            // regenerates unless burning: use fire
            if (tickCount % 20 == 0 && !isOnFire()) heal(3);
            if (tickCount % 100 == 0 && distanceToSqr(t) < 400) {
                AreaEffectCloud cloud = new AreaEffectCloud(world, t.getX(), t.getY(), t.getZ());
                cloud.setOwner(this);
                cloud.setRadius(3);
                cloud.setDuration(100);
                cloud.setWaitTime(20);
                cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                cloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                world.addFreshEntity(cloud);
            }
            // poison leap
            if (tickCount % 160 == 80 && onGround() && distanceToSqr(t) > 16) {
                Vec3 to = t.position().subtract(position()).normalize();
                setDeltaMovement(to.x * 1.5, 0.7, to.z * 1.5);
                hasImpulse = true;
                slam = true;
            } else if (slam && onGround() && tickCount % 160 > 90) {
                slam = false;
                for (Player p : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(4))) {
                    p.hurt(damageSources().mobAttack(this), 12);
                    p.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 2));
                }
                world.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + 0.3, getZ(), 80, 3, 0.2, 3, 0.1);
            }
            int wanted = getHealth() < getMaxHealth() / 3 ? 2 : getHealth() < getMaxHealth() * 2 / 3 ? 1 : 0;
            if (wanted > heads) {
                heads = wanted;
                addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 12000, heads - 1));
                heal(40);
                for (int i = 0; i < 3; i++) minion(world, EntityType.CAVE_SPIDER, t);
            }
        }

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
        public Knight(EntityType<? extends Knight> type, Level level) { super(type, level); xpReward = 250; }

        private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.loe_depths.ash_knight"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
        @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            bar.setProgress(getHealth() / getMaxHealth());
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive()) return;
            ServerLevel world = (ServerLevel) level();
            boolean rage = getHealth() < getMaxHealth() / 2;
            if (rage) {
                addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1));
                addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 0));
                world.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.5, getZ(), 3, 0.6, 1, 0.6, 0.02);
            }
            int wave = tickCount % (rage ? 100 : 160);
            // one second of smoke warns about the slam: jump away
            if (wave > (rage ? 80 : 140)) world.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.2, getZ(), 12, 3, 0.1, 3, 0);
            if (wave == 0) {
                for (Player p : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(6, 1, 6), Player::onGround)) {
                    p.hurt(damageSources().mobAttack(this), 14);
                    p.setSecondsOnFire(4);
                    p.knockback(1.6, getX() - p.getX(), getZ() - p.getZ());
                    p.hurtMarked = true;
                }
                world.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 20, 3, 0.2, 3, 0);
            }
            // meteor rain below 75%
            if (getHealth() < getMaxHealth() * 0.75F && tickCount % 220 == 110) {
                for (int i = 0; i < 9; i++) {
                    SmallFireball ball = new SmallFireball(world, t.getX() + random.nextInt(9) - 4, t.getY() + 12 + i,
                        t.getZ() + random.nextInt(9) - 4, 0, -0.1, 0);
                    ball.setOwner(this);
                    world.addFreshEntity(ball);
                }
            }
            if (tickCount % 90 == 45 && distanceToSqr(t) > 36) {
                Vec3 dir = t.position().subtract(position()).normalize();
                setDeltaMovement(dir.x * 1.6, 0.4, dir.z * 1.6);
                hasImpulse = true;
            }
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            // heavy plate: arrows barely work
            return super.hurt(source, Math.min(25, source.is(DamageTypeTags.IS_PROJECTILE) ? amount * 0.25F : amount));
        }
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
        public Reaper(EntityType<? extends Reaper> type, Level level) { super(type, level); xpReward = 250; }
        private boolean guards;

        @Override
        public boolean hurt(DamageSource source, float amount) { return super.hurt(source, Math.min(25, amount)); }
        @Override protected boolean isSunBurnTick() { return false; }


        private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.loe_depths.reaper"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
        @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            bar.setProgress(getHealth() / getMaxHealth());
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive()) return;
            ServerLevel world = (ServerLevel) level();
            if (tickCount % 100 == 0 && distanceToSqr(t) > 9)
                randomTeleport(t.getX() - t.getLookAngle().x * 2, t.getY(), t.getZ() - t.getLookAngle().z * 2, true);
            // soul drain: break line of sight to avoid it
            if (tickCount % 140 == 70 && distanceToSqr(t) < 256 && hasLineOfSight(t)) {
                t.hurt(damageSources().indirectMagic(this, this), 10);
                t.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
                t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                heal(25);
                Vec3 from = getEyePosition(), to = t.getEyePosition();
                for (int i = 0; i <= 20; i++) {
                    Vec3 at = from.lerp(to, i / 20.0);
                    world.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
                }
            }
            if (getHealth() < getMaxHealth() / 2 && tickCount % 400 == 1)
                for (int i = 0; i < 3; i++) minion(world, EntityType.VEX, t);
            // calls guards once below 25%
            if (!guards && getHealth() < getMaxHealth() / 4) {
                guards = true;
                for (int i = 0; i < 2; i++) minion(world, EntityType.WITHER_SKELETON, t);
            }
            // death sentence: a weakened player takes heavy damage
            if (tickCount % 60 == 15 && distanceToSqr(t) < 100 && t.getHealth() < t.getMaxHealth() * 0.3F)
                t.hurt(damageSources().indirectMagic(this, this), 8);
            if (getHealth() < getMaxHealth() / 3 && tickCount % 120 == 30)
                addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 50, 0));
        }

        @Override
        protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
            super.dropCustomDeathLoot(source, looting, byPlayer);
            spawnAtLocation(random(this, Gear.REAPER_ARMOR));
            if (random.nextFloat() < 0.35F) spawnAtLocation(random(this, Gear.REAPER_WEAPONS));
        }
    }
}
