package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Predicate;

/**
 * 镜像主角：时间机器第 10 次跳跃后出现的"未来的你"。
 *
 * <p>两种形态：
 * <ul>
 *   <li>敌对形态（默认）：瞬移近战强敌，掉落双粒子核心 / 记忆胶片 / 纪元残页；</li>
 *   <li><b>助战形态</b>（{@code setAlly(true)}）：击败过镜像主角且拥有无限跳跃的玩家
 *       在挑战至高神时，会出现一个助战的镜像主角，一起攻击三柱神与至高神。</li>
 * </ul>
 */
public class MirrorBoss extends Monster {

    private static final Predicate<Goal> ALL = goal -> true;

    private int blinkCooldown = 100;
    private boolean empowered;
    private boolean ally;

    public MirrorBoss(EntityType<? extends MirrorBoss> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 300;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1200.0D)
                .add(Attributes.ATTACK_DAMAGE, 35.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.36D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7D);
    }

    public void setAlly(boolean ally) {
        this.ally = ally;
        this.reconfigureGoals();
    }

    public boolean isAlly() {
        return this.ally;
    }

    @Override
    protected void registerGoals() {
        this.reconfigureGoals();
    }

    private void reconfigureGoals() {
        this.goalSelector.removeAllGoals(ALL);
        this.targetSelector.removeAllGoals(ALL);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3D, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        if (this.ally) {
            this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, PillarGod.class, true));
            this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SupremeBoss.class, true));
        } else {
            this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("DivineAlly", this.ally);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.ally = tag.getBoolean("DivineAlly");
        this.reconfigureGoals();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        BossScaling.scale(this);
        // 第 20 批：白紫色镜像粒子
        if (this.tickCount % 5 == 0 && this.level() instanceof net.minecraft.server.level.ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                    this.getX(), this.getY() + 1.2D, this.getZ(), 4, 0.5D, 1.0D, 0.5D, 0.01D);
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    this.getX(), this.getY() + 1.8D, this.getZ(), 2, 0.4D, 0.6D, 0.4D, 0.01D);
        }
        if (!this.empowered && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.empowered = true;
            this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 1));
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 0));
        }
        if (this.ally) {
            return;
        }
        if (--this.blinkCooldown <= 0) {
            Player target = this.level().getNearestPlayer(this, 24.0D);
            if (target != null) {
                double dx = target.getX() + (this.getRandom().nextDouble() - 0.5D) * 4.0D;
                double dz = target.getZ() + (this.getRandom().nextDouble() - 0.5D) * 4.0D;
                this.randomTeleport(dx, target.getY(), dz, true);
            }
            this.blinkCooldown = 100;
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        if (this.ally) {
            return;
        }
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            // 记录"击败过镜像主角"，至高神战触发助战的条件之一
            player.getPersistentData().putBoolean("divinebeast.killed_mirror", true);
        }
        this.spawnAtLocation(new ItemStack(ModItems.DUAL_PARTICLE_CORE.get()));
        this.spawnAtLocation(new ItemStack(ModItems.MEMORY_FILM.get()));
        this.spawnAtLocation(new ItemStack(ModItems.ERA_PAGE.get(), 2));
    }
}
