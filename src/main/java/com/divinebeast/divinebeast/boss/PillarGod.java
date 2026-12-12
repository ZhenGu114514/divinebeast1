package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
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
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 第 3 批：三柱神（智慧 / 生命 / 混沌）三阶段 BOSS。
 *
 * <p>血量变化驱动阶段切换：100%~66% 智慧（虚弱压制）→ 66%~33% 生命（持续治疗）→ 33% 以下混沌
 * （失明 + 随机瞬移 + 伤害提升）。掉落神话族之泪 / 纪元残页 / 虫甲 / 灵晶，补齐前两批材料来源。
 */
public class PillarGod extends Monster {

    private static final int PHASE_WISE = 0;
    private static final int PHASE_LIFE = 1;
    private static final int PHASE_CHAOS = 2;

    private int phase = PHASE_WISE;
    private int abilityCooldown = 20;
    private int announceCooldown;

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.divinebeast.pillar_god"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);

    public PillarGod(EntityType<? extends PillarGod> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 200;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1500.0D)
                .add(Attributes.ATTACK_DAMAGE, 30.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.36D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2D, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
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
        // 第 20 批：紫黑粒子气场
        if (this.tickCount % 5 == 0 && this.level() instanceof net.minecraft.server.level.ServerLevel auraLevel) {
            auraLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH,
                    this.getX(), this.getY() + 1.4D, this.getZ(), 3, 0.5D, 1.1D, 0.5D, 0.01D);
        }
        this.updatePhase();
        this.tickAbilities();
        if (this.announceCooldown > 0) {
            this.announceCooldown--;
        }
    }

    private void updatePhase() {
        float ratio = this.getHealth() / this.getMaxHealth();
        int next = ratio > 0.66F ? PHASE_WISE : ratio > 0.33F ? PHASE_LIFE : PHASE_CHAOS;
        if (next == this.phase) {
            return;
        }
        this.phase = next;
        if (this.phase == PHASE_LIFE) {
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 60, 1));
            this.announce(Component.translatable("divinebeast.pillar.phase_life"));
        } else if (this.phase == PHASE_CHAOS) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 180, 1));
            this.announce(Component.translatable("divinebeast.pillar.phase_chaos"));
        }
    }

    private void tickAbilities() {
        if (--this.abilityCooldown > 0) {
            return;
        }
        Player target = this.level().getNearestPlayer(this, 24.0D);
        if (target == null) {
            this.abilityCooldown = 40;
            return;
        }
        switch (this.phase) {
            case PHASE_LIFE -> {
                this.heal(20.0F);
                this.abilityCooldown = 20 * 6;
            }
            case PHASE_CHAOS -> {
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                double angle = this.getRandom().nextDouble() * Math.PI * 2.0D;
                this.randomTeleport(this.getX() + Math.cos(angle) * 6.0D,
                        this.getY(), this.getZ() + Math.sin(angle) * 6.0D, true);
                this.abilityCooldown = 20 * 5;
            }
            default -> {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                this.abilityCooldown = 20 * 8;
            }
        }
    }

    private void announce(Component message) {
        if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            for (ServerPlayer player : serverLevel.players()) {
                if (player.distanceToSqr(this) < 96.0D * 96.0D) {
                    player.sendSystemMessage(message.copy().withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.MYTH_TEAR.get(), 1 + this.getRandom().nextInt(2)));
        this.spawnAtLocation(new ItemStack(ModItems.ERA_PAGE.get(), 1));
        this.spawnAtLocation(new ItemStack(ModItems.CHITIN.get(), 2 + this.getRandom().nextInt(3)));
        this.spawnAtLocation(new ItemStack(ModItems.SPIRIT_CRYSTAL.get(), 2 + this.getRandom().nextInt(2)));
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
