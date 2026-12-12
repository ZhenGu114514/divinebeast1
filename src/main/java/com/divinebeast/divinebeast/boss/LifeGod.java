package com.divinebeast.divinebeast.boss;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 第 22 批：三柱神之一「生命」。
 *
 * <p>每次玩家死亡/进入虚界都会在虚界现身（混沌被击败后）。不主动攻击，
 * 直到玩家先动手；战斗中会持续自愈。
 */
public class LifeGod extends Monster {

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.divinebeast.life_god"),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);

    private int healCooldown = 40;
    /** 友善状态：不主动攻击、不反击；给完图腾一段时间后离去。 */
    private boolean friendly;

    public LifeGod(EntityType<? extends LifeGod> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 500;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ATTACK_DAMAGE, 22.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1D, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        // 只反击先动手的人
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** 友善状态：不主动攻击、不反击；给完图腾一段时间后离去。 */
    private boolean friendly;

    public void setFriendly(boolean value) {
        this.friendly = value;
        if (value) {
            this.setTarget(null);
            this.bossBar.setVisible(false);
        }
    }

    /** 友善状态不可被攻击（避免误伤友善的三柱神）。 */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.friendly) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (this.friendly) {
            this.setTarget(null);
            if (this.tickCount >= 200) {   // 友善现身 10 秒后离去
                this.discard();
                return;
            }
        }
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossBar.setName(this.getDisplayName());
        BossScaling.scale(this);
        if (--this.healCooldown <= 0) {
            this.healCooldown = 40;
            this.heal(8.0F);
        }
        if (this.tickCount % 5 == 0 && this.level() instanceof ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    this.getX(), this.getY() + 1.2D, this.getZ(), 4, 0.6D, 1.0D, 0.6D, 0.01D);
        }
    }

    @Override
    public void die(DamageSource source) {
        ServerPlayer player = PillarStages.killer(source);
        net.minecraft.world.phys.Vec3 deathPos = this.position();
        super.die(source);
        if (player != null && !this.level().isClientSide) {
            PillarStages.onPillarDeath(player, "life", deathPos);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.SPIRIT_CRYSTAL.get(), 6));
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.MYTH_TEAR.get(), 2));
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
