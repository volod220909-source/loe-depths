package com.loedepths;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class Effects {
    private static void effect(LivingEntity e, MobEffect type, int ticks, int amp) {
        e.addEffect(new MobEffectInstance(type, ticks, amp, false, false));
    }

    private static void modifier(ServerPlayer p, Attribute attr, int key, double value, AttributeModifier.Operation op) {
        AttributeInstance a = p.getAttribute(attr);
        UUID id = new UUID(0x10EDE97L, key);
        if (a == null) return;
        AttributeModifier old = a.getModifier(id);
        if (old != null && old.getAmount() == value) return;
        a.removeModifier(id);
        if (value != 0) a.addTransientModifier(new AttributeModifier(id, "loe_depths", value, op));
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        boolean hydra = Gear.fullSet(p, Gear.Mat.HYDRA), ash = Gear.fullSet(p, Gear.Mat.ASH), reaper = Gear.fullSet(p, Gear.Mat.REAPER);
        AttributeModifier.Operation add = AttributeModifier.Operation.ADDITION, mul = AttributeModifier.Operation.MULTIPLY_TOTAL;
        modifier(p, Attributes.ATTACK_DAMAGE, 1, Tree.sum(p, "DMG"), add);
        modifier(p, Attributes.MAX_HEALTH, 2, Tree.sum(p, "HP") + (hydra ? 20 : 0), add);
        modifier(p, Attributes.MOVEMENT_SPEED, 3, Tree.sum(p, "SPEED") / 100.0, mul);
        modifier(p, Attributes.ATTACK_SPEED, 4, Tree.sum(p, "ATKSPD") / 100.0, mul);
        modifier(p, Attributes.ARMOR, 5, Tree.sum(p, "ARMOR") + (ash ? 8 : 0), add);
        if (Tree.sum(p, "REGEN") > 0) effect(p, MobEffects.REGENERATION, 60, 0);
        if (hydra) effect(p, MobEffects.REGENERATION, 60, 1);
        if (ash) { effect(p, MobEffects.FIRE_RESISTANCE, 60, 0); effect(p, MobEffects.DAMAGE_RESISTANCE, 60, 1); }
        if (reaper) { effect(p, MobEffects.MOVEMENT_SPEED, 60, 1); effect(p, MobEffects.DAMAGE_BOOST, 60, 1); }
        if (hydra || ash || reaper)
            p.serverLevel().sendParticles(hydra ? ParticleTypes.HAPPY_VILLAGER : ash ? ParticleTypes.FLAME : ParticleTypes.WITCH,
                p.getX(), p.getY() + 1, p.getZ(), 8, 0.4, 0.6, 0.4, 0.01);
    }

    @SubscribeEvent
    public void hurt(LivingHurtEvent e) {
        LivingEntity t = e.getEntity();
        if (e.getSource().getDirectEntity() != null && e.getSource().getDirectEntity().getTags().contains("loe_hydra"))
            effect(t, MobEffects.POISON, 140, 2);
        if (e.getSource().getEntity() instanceof ServerPlayer p && p != t) {
            float amount = e.getAmount();
            if (p.getRandom().nextInt(100) < Tree.sum(p, "CRIT")) amount *= 1.5F;
            if (e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow)
                amount *= 1 + Tree.sum(p, "ARROW") / 100F;
            if (e.getSource().is(DamageTypes.INDIRECT_MAGIC)) amount *= 1 + Tree.sum(p, "MAGIC") / 100F;
            if (p.getRandom().nextInt(100) < Tree.sum(p, "POISON")) effect(t, MobEffects.POISON, 100, 1);
            if (p.getRandom().nextInt(100) < Tree.sum(p, "BURN")) t.setSecondsOnFire(5);
            // weapon effects only for direct melee hits
            if (e.getSource().is(DamageTypes.PLAYER_ATTACK)) {
                Item held = p.getMainHandItem().getItem();
                if (held == Gear.FANG.get()) {
                    if (t.hasEffect(MobEffects.POISON)) p.heal(3);
                    if (p.getRandom().nextFloat() < 0.25F) effect(t, MobEffects.POISON, 100, 1);
                } else if (held == Gear.CLAYMORE.get()) {
                    if (t.isOnFire()) amount *= 1.5F;
                    t.setSecondsOnFire(5);
                } else if (held == Gear.SPEAR.get() && p.getRandom().nextFloat() < 0.2F) {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(p.level());
                    if (bolt != null) {
                        bolt.setVisualOnly(true);
                        bolt.moveTo(t.position());
                        p.level().addFreshEntity(bolt);
                        amount += 10;
                    }
                } else if (held == Gear.SCYTHE.get()) {
                    p.heal(amount * 0.2F);
                    for (LivingEntity near : p.level().getEntitiesOfClass(Monster.class, t.getBoundingBox().inflate(3), m -> m != t))
                        near.hurt(p.damageSources().indirectMagic(p, p), amount * 0.5F);
                }
            }
            p.heal(amount * Tree.sum(p, "LEECH") / 100F);
            e.setAmount(amount);
        }
        if (t instanceof ServerPlayer p && e.getSource().getEntity() instanceof LivingEntity attacker && attacker != p
                && !e.getSource().is(DamageTypes.THORNS)) {
            if (Tree.sum(p, "REFLECT") > 0) attacker.hurt(p.damageSources().thorns(p), e.getAmount() * Tree.sum(p, "REFLECT") / 100F);
            if (Gear.fullSet(p, Gear.Mat.ASH)) attacker.setSecondsOnFire(5);
        }
    }

    @SubscribeEvent
    public void immunity(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getEffectInstance().getEffect() == MobEffects.POISON
                && Gear.fullSet(p, Gear.Mat.HYDRA)) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Tree.sum(p, "NOFALL") > 0) e.setCanceled(true);
    }

    @SubscribeEvent
    public void kill(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            Tree.addXp(p, (int) Math.max(5, e.getEntity().getMaxHealth()));
            p.heal(Tree.sum(p, "KILLHEAL"));
        }
    }

    @SubscribeEvent
    public void join(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) Tree.sync(p); }
    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) Tree.sync(p); }
    @SubscribeEvent
    public void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) Tree.sync(p); }
    @SubscribeEvent
    public void clone(PlayerEvent.Clone e) { Tree.copy(e.getOriginal(), e.getEntity()); }
}
