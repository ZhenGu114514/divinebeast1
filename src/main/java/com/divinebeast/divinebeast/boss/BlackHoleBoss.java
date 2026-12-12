package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.Vec3;

/**
 * 第 7 批：原初黑洞意识。
 *
 * <p>兽"回收"的外在表现：高血量、抗击退、持续把周围实体拉向自己。
 * 掉落奇点核心（时间机器 / 后续内容的关键材料）。
 */
public class BlackHoleBoss extends Monster {

    public BlackHoleBoss(EntityType<? extends BlackHoleBoss> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 400;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2000.0D)
                .add(Attributes.ATTACK_DAMAGE, 25.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, false));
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
        BossScaling.scale(this);
        // 第 20 批：黑洞周围的紫色传送门粒子
        if (this.tickCount % 4 == 0 && this.level() instanceof net.minecraft.server.level.ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    this.getX(), this.getY() + 1.2D, this.getZ(), 6, 0.8D, 1.2D, 0.8D, 0.03D);
        }
        if (this.tickCount % 10 != 0) {
            return;
        }
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(16.0D), e -> e != this && e.isAlive())) {
            Vec3 pull = this.position().subtract(entity.position());
            double distance = pull.length();
            if (distance < 0.5D) {
                continue;
            }
            Vec3 push = pull.normalize().scale(0.08D);
            entity.push(push.x, push.y, push.z);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.SINGULARITY_CORE.get()));
        this.spawnAtLocation(new ItemStack(ModItems.ERA_PAGE.get(), 2));
    }

    /** 终局 BOSS 不会被摔死。 */
    @Override
    protected boolean causeFallDamage(float fallDistance, float multiplier,
                                      net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }
}
