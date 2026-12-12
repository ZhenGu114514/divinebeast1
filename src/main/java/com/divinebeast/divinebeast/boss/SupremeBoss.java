package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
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

/**
 * 第 7 批：至高神（隐藏终局 BOSS）。
 *
 * <p>每次轮回中第一个诞生的意识：血量低于 50% 时召唤两名三柱神分身，
 * 周期性释放冲击波。需毁灭纪元才可召唤。
 */
public class SupremeBoss extends Monster {

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.divinebeast.supreme_boss"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);

    private boolean minionsSpawned;
    private boolean allyMirrorSpawned;
    private int shockCooldown = 100;

    public SupremeBoss(EntityType<? extends SupremeBoss> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 800;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4000.0D)
                .add(Attributes.ATTACK_DAMAGE, 50.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, false));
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
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossBar.setName(this.getDisplayName());
        BossScaling.scale(this);
        // 第 20 批：金白色神光粒子，凸显至高神的存在感
        if (this.tickCount % 4 == 0 && this.level() instanceof net.minecraft.server.level.ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    this.getX(), this.getY() + 1.5D, this.getZ(), 5, 0.6D, 1.2D, 0.6D, 0.02D);
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.FIREWORK,
                    this.getX(), this.getY() + 2.2D, this.getZ(), 3, 0.8D, 0.3D, 0.8D, 0.02D);
        }
        // 助战镜像主角：击败过镜像主角 + 拥有无限跳跃的玩家挑战时出现
        if (!this.allyMirrorSpawned && this.tickCount % 20 == 0) {
            Player near = this.level().getNearestPlayer(this, 64.0D);
            if (near instanceof ServerPlayer serverPlayer
                    && serverPlayer.getPersistentData().getBoolean("divinebeast.killed_mirror")
                    && com.divinebeast.divinebeast.world.TimeMachineSystem.unlimited(serverPlayer)) {
                this.allyMirrorSpawned = true;
                MirrorBoss ally = ModEntities.MIRROR_BOSS.get().create(this.level());
                if (ally != null) {
                    ally.setAlly(true);
                    ally.setCustomName(Component.translatable("entity.divinebeast.ally_mirror"));
                    ally.moveTo(serverPlayer.getX() + 2.0D, serverPlayer.getY(),
                            serverPlayer.getZ() + 2.0D, serverPlayer.getYRot(), 0.0F);
                    this.level().addFreshEntity(ally);
                    announce("divinebeast.supreme.ally");
                }
            }
        }
        if (!this.minionsSpawned && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.minionsSpawned = true;
            for (int i = 0; i < 2; i++) {
                PillarGod minion = ModEntities.PILLAR_GOD.get().create(this.level());
                if (minion != null) {
                    minion.moveTo(this.getX() + (i == 0 ? 4 : -4), this.getY(), this.getZ(),
                            this.getYRot(), 0.0F);
                    this.level().addFreshEntity(minion);
                }
            }
            announce("divinebeast.supreme.minions");
        }
        if (--this.shockCooldown <= 0) {
            this.shockCooldown = 60;
            for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class,
                    this.getBoundingBox().inflate(8.0D), e -> e != this && e.isAlive())) {
                entity.hurt(this.damageSources().magic(), 8.0F);
            }
        }
    }

    private void announce(String key) {
        if (this.level() instanceof ServerLevel serverLevel) {
            for (ServerPlayer player : serverLevel.players()) {
                player.sendSystemMessage(Component.translatable(key)
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.DUAL_PARTICLE_CORE.get(), 2));
        this.spawnAtLocation(new ItemStack(ModItems.MYTH_TEAR.get(), 5));
        this.spawnAtLocation(new ItemStack(ModItems.ERA_PAGE.get(), 3));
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

    /** 终局 BOSS 不会被摔死（曾出现召唤后从高空直接摔死、玩家看不到模型的问题）。 */
    @Override
    protected boolean causeFallDamage(float fallDistance, float multiplier,
                                      net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }
}
