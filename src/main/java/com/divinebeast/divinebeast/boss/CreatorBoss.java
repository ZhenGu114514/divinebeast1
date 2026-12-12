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
 * 第 22 批终局：三柱神（混沌 / 生命 / 智慧）全部被击败后融合而成的「创生者」。
 *
 * <p>按血量分三段，逐段继承三位柱神的能力：
 * 混沌（瞬移 + 失明）→ 生命（自愈）→ 智慧（虚弱 + 高伤害）。
 */
public class CreatorBoss extends Monster {

    private static final int PHASE_CHAOS = 0;
    private static final int PHASE_LIFE = 1;
    private static final int PHASE_WISDOM = 2;

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.divinebeast.creator_boss"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);

    private int phase = PHASE_CHAOS;
    private int abilityCooldown = 80;

    public CreatorBoss(EntityType<? extends CreatorBoss> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 2000;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 3600.0D)
                .add(Attributes.ATTACK_DAMAGE, 55.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.40D)
                .add(Attributes.FOLLOW_RANGE, 96.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25D, false));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 48.0F));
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
        float ratio = this.getHealth() / this.getMaxHealth();
        int next = ratio > 0.66F ? PHASE_CHAOS : ratio > 0.33F ? PHASE_LIFE : PHASE_WISDOM;
        if (next != this.phase) {
            this.phase = next;
            switch (this.phase) {
                case PHASE_LIFE -> {
                    this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 120, 2));
                    PillarStages.broadcast((ServerLevel) this.level(), Component.translatable(
                            "divinebeast.pillar.creator_phase_life").withStyle(net.minecraft.ChatFormatting.GREEN));
                }
                case PHASE_WISDOM -> {
                    this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 1));
                    PillarStages.broadcast((ServerLevel) this.level(), Component.translatable(
                            "divinebeast.pillar.creator_phase_wisdom").withStyle(net.minecraft.ChatFormatting.AQUA));
                }
                default -> {
                }
            }
        }
        if (--this.abilityCooldown <= 0) {
            this.abilityCooldown = 120;
            Player target = this.level().getNearestPlayer(this, 48.0D);
            if (target != null) {
                switch (this.phase) {
                    case PHASE_CHAOS -> {
                        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                        double angle = this.getRandom().nextDouble() * Math.PI * 2.0D;
                        this.randomTeleport(this.getX() + Math.cos(angle) * 9.0D, this.getY(),
                                this.getZ() + Math.sin(angle) * 9.0D, true);
                    }
                    case PHASE_LIFE -> this.heal(40.0F);
                    default -> {
                        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    }
                }
            }
        }
        if (this.tickCount % 4 == 0 && this.level() instanceof ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    this.getX(), this.getY() + 1.6D, this.getZ(), 5, 0.9D, 1.3D, 0.9D, 0.02D);
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH,
                    this.getX(), this.getY() + 1.0D, this.getZ(), 3, 0.7D, 0.9D, 0.7D, 0.01D);
        }
    }

    @Override
    public void die(DamageSource source) {
        ServerPlayer player = PillarStages.killer(source);
        super.die(source);
        if (!this.level().isClientSide) {
            PillarStages.broadcast((ServerLevel) this.level(), Component.translatable(
                    "divinebeast.pillar.creator_dead").withStyle(net.minecraft.ChatFormatting.GOLD,
                    net.minecraft.ChatFormatting.BOLD));
            if (player != null) {
                com.divinebeast.divinebeast.skill.AdvancementSystem.award(player, "creator");
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.TRANSCENDENCE_PROOF.get(), 2));
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.SINGULARITY_CORE.get(), 2));
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.divinebeast.divinebeast.item.ModItems.ERA_PAGE.get(), 8));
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
