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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 第 22 批：三柱神之一「智慧」。
 *
 * <p>用「银之匙」（黑曜石 + 钻石合成）召唤。战斗中会施加虚弱/失明并短距瞬移。
 */
public class WisdomGod extends Monster {

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.divinebeast.wisdom_god"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

    private int abilityCooldown = 80;
    /** 友善状态：不攻击；掉落矿物奖励后 5 秒内离去。 */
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

    public WisdomGod(EntityType<? extends WisdomGod> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 550;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1100.0D)
                .add(Attributes.ATTACK_DAMAGE, 30.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, false));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (this.friendly) {
            this.setTarget(null);
            if (this.tickCount % 10 == 0 && this.level() instanceof ServerLevel auraLevel) {
                auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        this.getX(), this.getY() + 1.2D, this.getZ(), 3, 0.5D, 0.8D, 0.5D, 0.02D);
            }
            if (this.tickCount >= 100) {   // 友善现身 5 秒后离去
                this.discard();
                return;
            }
        }
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossBar.setName(this.getDisplayName());
        BossScaling.scale(this);
        if (--this.abilityCooldown <= 0) {
            this.abilityCooldown = 100;
            Player target = this.level().getNearestPlayer(this, 32.0D);
            if (target != null) {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                double angle = this.getRandom().nextDouble() * Math.PI * 2.0D;
                this.randomTeleport(this.getX() + Math.cos(angle) * 7.0D, this.getY(),
                        this.getZ() + Math.sin(angle) * 7.0D, true);
            }
        }
        if (this.tickCount % 5 == 0 && this.level() instanceof ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                    this.getX(), this.getY() + 1.3D, this.getZ(), 4, 0.6D, 1.1D, 0.6D, 0.05D);
        }
    }

    @Override
    public void die(DamageSource source) {
        ServerPlayer player = PillarStages.killer(source);
        net.minecraft.world.phys.Vec3 deathPos = this.position();
        super.die(source);
        if (player != null && !this.level().isClientSide) {
            PillarStages.onPillarDeath(player, "wisdom", deathPos);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.ERA_PAGE.get(), 3));
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.TRANSCENDENCE_PROOF.get()));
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
