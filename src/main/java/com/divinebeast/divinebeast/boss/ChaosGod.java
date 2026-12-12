package com.divinebeast.divinebeast.boss;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 第 23 批：三柱神之一「混沌」。
 *
 * <p>旧版"保持 100~150 格距离 / 你靠近就远离"的行为已按新设定移除：
 * 在虚界使用三柱神祭品后，混沌会直接出现在玩家面前，并**一直主动逼近玩家**，
 * 不再远离。它会周期性让附近玩家短暂失明，作为近战 BOSS 被击败。
 */
public class ChaosGod extends Monster {

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.divinebeast.chaos_god"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);

    private int attackCooldown = 20;
    private int blindCooldown = 100;

    public ChaosGod(EntityType<? extends ChaosGod> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.xpReward = 600;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1200.0D)
                .add(Attributes.ATTACK_DAMAGE, 25.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.45D)
                .add(Attributes.FOLLOW_RANGE, 256.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossBar.setName(this.getDisplayName());
        BossScaling.scale(this);
        Player target = this.level().getNearestPlayer(this, 128.0D);
        if (target != null) {
            this.getLookControl().setLookAt(target, 60.0F, 60.0F);
            Vec3 toTarget = new Vec3(target.getX() - this.getX(),
                    target.getY() + 1.0D - this.getY(),
                    target.getZ() - this.getZ());
            double distance = toTarget.length();
            if (distance > 1.0E-3D) {
                Vec3 dir = toTarget.scale(1.0D / distance);
                double speed = distance > 3.0D ? 0.42D : 0.10D;
                this.setDeltaMovement(dir.x * speed, dir.y * speed, dir.z * speed);
            }
            this.hurtMarked = false;
            if (--this.attackCooldown <= 0 && this.distanceTo(target) < 3.4D) {
                this.attackCooldown = 20;
                this.doHurtTarget(target);
            }
            if (--this.blindCooldown <= 0) {
                this.blindCooldown = 160;
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                if (this.level() instanceof ServerLevel auraLevel) {
                    auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SQUID_INK,
                            this.getX(), this.getY() + 1.2D, this.getZ(), 20, 1.5D, 1.5D, 1.5D, 0.1D);
                }
            }
        }
        if (this.tickCount % 5 == 0 && this.level() instanceof ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    this.getX(), this.getY() + 1.2D, this.getZ(), 4, 0.6D, 1.0D, 0.6D, 0.02D);
        }
    }

    @Override
    public void die(DamageSource source) {
        ServerPlayer player = PillarStages.killer(source);
        Vec3 deathPos = this.position();
        super.die(source);
        if (player != null && !this.level().isClientSide) {
            PillarStages.onPillarDeath(player, "chaos", deathPos);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(com.divinebeast.divinebeast.item.ModItems.ERA_PAGE.get(), 2));
        this.spawnAtLocation(new ItemStack(com.divinebeast.divinebeast.item.ModItems.SPIRIT_CRYSTAL.get(), 4));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }
}
