package com.divinebeast.divinebeast.skill;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.SkillSyncMessage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 第 13 批：技能系统（99 技能：实线 44 / 虚线 44 / 共通 11）。
 *
 * <p>技能点上限 {@link SkillTrees#MAX_POINTS}；达到上限后不再获得、物品也不再消耗。
 * 每级技能消耗递增（1/3/5/7，共通 6），同家族按层级依次解锁。
 * 效果为"固定值 + 百分比"汇总：生命/护甲/攻击/移速/幸运/击退抗性为属性加成，
 * 闪避/吸血/回血/减伤/反伤/暴击/情绪相关为事件结算。
 */
public final class SkillSystem {

    public static final float MAX_EMOTION = 1000.0F;
    public static final float EMOTION_PER_POINT = 200.0F;
    public static final long REVIVE_COOLDOWN_TICKS = 6000L;

    private static final String K_EMOTION = "divinebeast.emotion";
    private static final String K_ACCUM = "divinebeast.emotion_accum";
    private static final String K_POINTS = "divinebeast.skill_points";
    private static final String K_REAL = "divinebeast.skill_real";
    private static final String K_VOID = "divinebeast.skill_void";
    private static final String K_COMMON = "divinebeast.skill_common";
    private static final String K_REVIVE_CD = "divinebeast.revive_cd";
    private static final String K_GAZE = "divinebeast.gaze";

    private SkillSystem() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(SkillSystem::onHurt);
        MinecraftForge.EVENT_BUS.addListener(SkillSystem::onDeath);
        MinecraftForge.EVENT_BUS.addListener(SkillSystem::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(SkillSystem::onLogin);
    }

    // ------------------------------------------------------------------
    // 存档读写
    // ------------------------------------------------------------------
    public static float emotionOf(Player player) {
        return player.getPersistentData().getFloat(K_EMOTION);
    }

    public static int pointsOf(Player player) {
        return player.getPersistentData().getInt(K_POINTS);
    }

    public static long mask(Player player, int tree) {
        String key = switch (tree) {
            case SkillTrees.REAL -> K_REAL;
            case SkillTrees.VOID -> K_VOID;
            default -> K_COMMON;
        };
        return player.getPersistentData().getLong(key);
    }

    private static void setMask(Player player, int tree, long value) {
        player.getPersistentData().putLong(switch (tree) {
            case SkillTrees.REAL -> K_REAL;
            case SkillTrees.VOID -> K_VOID;
            default -> K_COMMON;
        }, value);
    }

    public static long[] masks(Player player) {
        return new long[]{mask(player, SkillTrees.REAL), mask(player, SkillTrees.VOID),
                mask(player, SkillTrees.COMMON)};
    }

    public static boolean isUnlocked(Player player, int tree, int index) {
        return (mask(player, tree) & (1L << index)) != 0L;
    }

    public static boolean canUnlock(Player player, int tree, int index) {
        if (isUnlocked(player, tree, index) || pointsOf(player) < SkillTrees.node(tree, index).cost) {
            return false;
        }
        int previous = SkillTrees.requiredPrevious(tree, index);
        return previous < 0 || isUnlocked(player, tree, previous);
    }

    public static boolean isMaxed(Player player) {
        return pointsOf(player) >= SkillTrees.MAX_POINTS;
    }

    /** 客户端请求解锁一个技能。 */
    public static void tryUnlock(ServerPlayer player, int tree, int index) {
        if (tree < 0 || tree > 2 || index < 0 || index >= SkillTrees.count(tree)) {
            return;
        }
        if (isUnlocked(player, tree, index)) {
            return;
        }
        int previous = SkillTrees.requiredPrevious(tree, index);
        if (previous >= 0 && !isUnlocked(player, tree, previous)) {
            player.displayClientMessage(Component.translatable("skill.divinebeast.need_previous")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        var node = SkillTrees.node(tree, index);
        int points = pointsOf(player);
        if (points < node.cost) {
            player.displayClientMessage(Component.translatable("skill.divinebeast.no_point")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        player.getPersistentData().putInt(K_POINTS, points - node.cost);
        setMask(player, tree, mask(player, tree) | (1L << index));
        refreshAttributes(player);
        player.displayClientMessage(Component.translatable("skill.divinebeast.unlocked",
                Component.translatable(node.family.nameKey)).withStyle(ChatFormatting.GOLD), false);
        sync(player);
    }

    public static void addSkillPoints(Player player, int points) {
        if (player.level().isClientSide || points <= 0) {
            return;
        }
        var data = player.getPersistentData();
        int current = data.getInt(K_POINTS);
        int next = Math.min(SkillTrees.MAX_POINTS, current + points);
        if (next <= current) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("skill.divinebeast.points_max")
                        .withStyle(ChatFormatting.GRAY), true);
            }
            return;
        }
        data.putInt(K_POINTS, next);
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("skill.divinebeast.point_item", next - current)
                    .withStyle(ChatFormatting.AQUA), false);
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.6F);
            // 立即同步到客户端：技能点/技能界面立刻显示，不需要再点一下
            sync(sp);
        }
    }

    public static void addEmotion(Player player, float amount) {
        if (player.level().isClientSide || amount <= 0.0F) {
            return;
        }
        var data = player.getPersistentData();
        double gainBonus = skillsSealed(player) ? 0.0D
                : SkillTrees.totalPercent(masks(player), SkillTrees.Family.EMOTION_GAIN);
        float gain = amount * (1.0F + (float) gainBonus);
        float before = data.getFloat(K_EMOTION);
        float emotion = Math.min(MAX_EMOTION, before + gain);
        float applied = emotion - before;
        data.putFloat(K_EMOTION, emotion);
        float accum = data.getFloat(K_ACCUM) + gain;
        int gained = 0;
        while (accum >= EMOTION_PER_POINT) {
            accum -= EMOTION_PER_POINT;
            gained++;
        }
        data.putFloat(K_ACCUM, accum);
        if (player instanceof ServerPlayer sp && applied != 0.0F) {
            // 情绪每次变化都单独推给客户端，HUD 上显示 +X
            Networking.sendToPlayer(sp, new com.divinebeast.divinebeast.net.EmotionChangeMessage(applied));
        }
        if (gained > 0 && player instanceof ServerPlayer sp) {
            addSkillPoints(sp, gained);
        }
    }

    public static boolean hasGaze(Player player) {
        return player.getPersistentData().getBoolean(K_GAZE);
    }

    public static void grantGaze(ServerPlayer player) {
        player.getPersistentData().putBoolean(K_GAZE, true);
        player.displayClientMessage(Component.translatable("divinebeast.gaze.gain")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1.0F, 0.5F);
    }

    // ------------------------------------------------------------------
    // 属性汇总
    // ------------------------------------------------------------------
    /** 救赎 / 本心 装备时：技能效果全部封印（标记由 Curios 侧的 AscensionEffects 写入，避免直接依赖 Curios）。 */
    private static boolean skillsSealed(Player player) {
        return player.getPersistentData().getBoolean("divinebeast.skills_sealed");
    }

    public static void refreshAttributes(Player player) {
        // 救赎 / 本心：技能树加成全部失效（情绪加成与『祂』注视不属于技能树，保留）
        long[] masks = skillsSealed(player) ? new long[]{0L, 0L, 0L} : masks(player);
        apply(player, Attributes.MAX_HEALTH, "tree_hp",
                SkillTrees.totalFlat(masks, SkillTrees.Family.MAX_HEALTH),
                SkillTrees.totalPercent(masks, SkillTrees.Family.MAX_HEALTH));
        apply(player, Attributes.ARMOR, "tree_armor",
                SkillTrees.totalFlat(masks, SkillTrees.Family.ARMOR),
                SkillTrees.totalPercent(masks, SkillTrees.Family.ARMOR));
        apply(player, Attributes.ATTACK_DAMAGE, "tree_atk",
                SkillTrees.totalFlat(masks, SkillTrees.Family.ATTACK),
                SkillTrees.totalPercent(masks, SkillTrees.Family.ATTACK));
        apply(player, Attributes.MOVEMENT_SPEED, "tree_speed",
                0.0D, SkillTrees.totalPercent(masks, SkillTrees.Family.SPEED));
        apply(player, Attributes.LUCK, "tree_luck",
                SkillTrees.totalFlat(masks, SkillTrees.Family.LUCK), 0.0D);
        apply(player, Attributes.KNOCKBACK_RESISTANCE, "tree_kb",
                SkillTrees.totalFlat(masks, SkillTrees.Family.KNOCKBACK), 0.0D);
        // 情绪加成
        double ratio = Math.min(1.0D, emotionOf(player) / MAX_EMOTION);
        apply(player, Attributes.ATTACK_DAMAGE, "emotion_atk", ratio * 12.0D, ratio * 0.25D);
        apply(player, Attributes.ARMOR, "emotion_armor", ratio * 10.0D, ratio * 0.25D);
        apply(player, Attributes.MAX_HEALTH, "emotion_hp", ratio * 10.0D, ratio * 0.20D);
        // 『祂』的注视
        double gaze = hasGaze(player) ? 0.15D : 0.0D;
        apply(player, Attributes.ATTACK_DAMAGE, "gaze_atk", 0.0D, gaze);
        apply(player, Attributes.MAX_HEALTH, "gaze_hp", 0.0D, gaze);
    }

    private static void apply(Player player, net.minecraft.world.entity.ai.attributes.Attribute attribute,
                              String key, double flat, double percent) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        UUID flatId = uuid("divinebeast/skill/" + key + "/flat");
        UUID percentId = uuid("divinebeast/skill/" + key + "/pct");
        if (instance.getModifier(flatId) != null) {
            instance.removeModifier(flatId);
        }
        if (instance.getModifier(percentId) != null) {
            instance.removeModifier(percentId);
        }
        if (Math.abs(flat) > 1.0E-6D) {
            instance.addPermanentModifier(new AttributeModifier(flatId,
                    "divinebeast_skill_" + key + "_flat", flat,
                    AttributeModifier.Operation.ADDITION));
        }
        if (Math.abs(percent) > 1.0E-6D) {
            instance.addPermanentModifier(new AttributeModifier(percentId,
                    "divinebeast_skill_" + key + "_pct", percent,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static UUID uuid(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    public static void sync(ServerPlayer player) {
        Networking.sendToPlayer(player, new SkillSyncMessage(
                Math.round(emotionOf(player)), Math.round(MAX_EMOTION),
                pointsOf(player), SkillTrees.MAX_POINTS,
                mask(player, SkillTrees.REAL), mask(player, SkillTrees.VOID),
                mask(player, SkillTrees.COMMON),
                player.getPersistentData().getInt("divinebeast.time_jumps"),
                com.divinebeast.divinebeast.world.TimeMachineSystem.unlimited(player) ? 1 : 0,
                com.divinebeast.divinebeast.world.EraSystem.era(player)));
    }

    // ------------------------------------------------------------------
    // 事件
    // ------------------------------------------------------------------
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            refreshAttributes(sp);
            sync(sp);
        }
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        // 每 10 tick 同步一次客户端（技能点/情绪/技能树状态），保证 HUD 与技能界面实时
        if (player.tickCount % 10 == 0) {
            sync(player);
        }
        if (player.tickCount % 20 == 0) {
            refreshAttributes(player);
        }
        if (player.tickCount % 40 == 0) {
            float emotion = emotionOf(player);
            if (emotion > 0.0F) {
                float applied = Math.min(1.0F, emotion);
                player.getPersistentData().putFloat(K_EMOTION, Math.max(0.0F, emotion - 1.0F));
                Networking.sendToPlayer(player,
                        new com.divinebeast.divinebeast.net.EmotionChangeMessage(-applied));
            }
            long[] own = skillsSealed(player) ? new long[]{0L, 0L, 0L} : masks(player);
            double regen = SkillTrees.totalFlat(own, SkillTrees.Family.REGEN);
            if (regen > 0.0D && player.getHealth() < player.getMaxHealth()) {
                player.heal((float) regen);
            }
            int jump = (int) SkillTrees.totalFlat(own, SkillTrees.Family.JUMP);
            if (jump > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.JUMP, 60,
                        Math.max(0, jump - 1), false, false, false));
            }
            int absorption = (int) SkillTrees.totalFlat(own,
                    SkillTrees.Family.ABSORPTION);
            if (absorption > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 60,
                        Math.max(0, absorption - 1), false, false, false));
            }
        }
    }

    private static void onHurt(LivingHurtEvent event) {
        long[] masks = null;
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) {
            masks = skillsSealed(attacker) ? new long[]{0L, 0L, 0L} : masks(attacker);
            addEmotion(attacker, 1.0F);
            // 技能吸血
            double lifesteal = SkillTrees.totalPercent(masks, SkillTrees.Family.LIFESTEAL);
            if (lifesteal > 0.0D) {
                attacker.heal((float) (event.getAmount() * lifesteal));
            }
            // 暴击
            double crit = SkillTrees.totalPercent(masks, SkillTrees.Family.CRIT);
            if (crit > 0.0D && attacker.getRandom().nextDouble() < crit) {
                event.setAmount(event.getAmount() * 2.0F);
                if (attacker.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                            event.getEntity().getX(), event.getEntity().getY() + 1.0D,
                            event.getEntity().getZ(), 8, 0.3D, 0.3D, 0.3D, 0.1D);
                }
            }
            // 情绪攻击加成
            double emotionAttack = SkillTrees.totalPercent(masks, SkillTrees.Family.EMOTION_ATTACK);
            if (emotionAttack > 0.0D) {
                double ratio = emotionOf(attacker) / MAX_EMOTION;
                event.setAmount(event.getAmount() * (1.0F + (float) (emotionAttack * ratio * 2.0D)));
            }
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long[] own = skillsSealed(player) ? new long[]{0L, 0L, 0L} : masks(player);
        addEmotion(player, 3.0F);
        // 闪避
        double dodge = SkillTrees.totalFlat(own, SkillTrees.Family.DODGE);
        if (dodge > 0.0D && player.getRandom().nextDouble() < dodge) {
            event.setCanceled(true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.8F);
            if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        player.getX(), player.getY() + 1.0D, player.getZ(), 10,
                        0.3D, 0.3D, 0.3D, 0.02D);
            }
            return;
        }
        // 减伤
        double reduction = SkillTrees.totalPercent(own, SkillTrees.Family.DAMAGE_REDUCTION);
        if (reduction > 0.0D) {
            event.setAmount(event.getAmount() * (1.0F - (float) Math.min(0.8D, reduction)));
        }
        // 受伤回血
        double heal = SkillTrees.totalFlat(own, SkillTrees.Family.HEAL_ON_HURT);
        if (heal > 0.0D) {
            player.heal((float) heal);
        }
        // 反伤（防递归：反伤造成的伤害不再触发反伤）
        double thorns = SkillTrees.totalFlat(own, SkillTrees.Family.THORNS);
        if (thorns > 0.0D && event.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != player && !"thorns".equals(event.getSource().getMsgId())) {
            attacker.hurt(player.damageSources().thorns(player), (float) thorns);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            addEmotion(killer, 12.0F);
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide) {
            return;
        }
        boolean revive = !skillsSealed(player) && (mask(player, SkillTrees.COMMON)
                & (1L << (SkillTrees.COMMON_NODES - 1))) != 0L;
        if (!revive) {
            return;
        }
        long now = player.level().getGameTime();
        long last = player.getPersistentData().getLong(K_REVIVE_CD);
        if (now - last < REVIVE_COOLDOWN_TICKS) {
            player.displayClientMessage(Component.translatable("skill.divinebeast.revive_cd")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        player.getPersistentData().putLong(K_REVIVE_CD, now);
        event.setCanceled(true);
        player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.75F));
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WITHER);
        player.clearFire();
        player.displayClientMessage(Component.translatable("skill.divinebeast.revive")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
