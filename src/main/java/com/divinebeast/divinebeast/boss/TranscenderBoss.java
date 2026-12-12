package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 第 7 批：超脱者。
 *
 * <p>脱离『兽』之后失去超凡力量的形态：免疫魔法伤害，纯物理强敌，频繁瞬移。
 * 掉落超脱之证。
 */
public class TranscenderBoss extends Monster {

    private int blinkCooldown = 60;

    public TranscenderBoss(EntityType<? extends TranscenderBoss> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 500;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1800.0D)
                .add(Attributes.ATTACK_DAMAGE, 45.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.45D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3D, false));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 失去超凡力量后对魔法完全免疫
        String msgId = source.getMsgId();
        if ("magic".equals(msgId) || "indirectMagic".equals(msgId) || "wither".equals(msgId)) {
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
        BossScaling.scale(this);
        // 第 20 批：银青色电光粒子
        if (this.tickCount % 5 == 0 && this.level() instanceof net.minecraft.server.level.ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    this.getX(), this.getY() + 1.2D, this.getZ(), 4, 0.5D, 1.0D, 0.5D, 0.02D);
        }
        if (--this.blinkCooldown <= 0) {
            Player target = this.level().getNearestPlayer(this, 32.0D);
            if (target != null) {
                double dx = target.getX() + (this.getRandom().nextDouble() - 0.5D) * 5.0D;
                double dz = target.getZ() + (this.getRandom().nextDouble() - 0.5D) * 5.0D;
                this.randomTeleport(dx, target.getY(), dz, true);
            }
            this.blinkCooldown = 60;
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.TRANSCENDENCE_PROOF.get()));
        this.spawnAtLocation(new ItemStack(ModItems.DUAL_PARTICLE_CORE.get()));
        this.spawnAtLocation(new ItemStack(ModItems.ERA_PAGE.get(), 2));
    }

    /** 终局 BOSS 不会被摔死。 */
    @Override
    protected boolean causeFallDamage(float fallDistance, float multiplier,
                                      net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }
}
