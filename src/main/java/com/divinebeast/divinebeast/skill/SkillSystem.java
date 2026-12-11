package com.divinebeast.divinebeast.skill;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.SkillSyncMessage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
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
 * 第 2 批：情绪值 + 技能点 + 实/虚两系技能树（服务端权威）。
 *
 * <p>情绪值来源：受伤、命中、击杀；每累计 200 点情绪获得 1 技能点；
 * 右键食用虚粒 / 实粒及其上位物品也能直接获得技能点（见 SkillPointItem）。
 * 技能效果：属性加成（生命/护甲/攻击/击退抗性）、受伤回血、自动回血、闪避、
 * 吸血、情绪增益、死亡复生等。
 */
public final class SkillSystem {

    public static final float MAX_EMOTION = 1000.0F;
    /** 每累计这么多情绪给 1 个技能点 */
    public static final float EMOTION_PER_POINT = 200.0F;
    /** 死亡复生冷却（tick） */
    public static final long REVIVE_COOLDOWN_TICKS = 6000L;

    private static final String K_EMOTION = "divinebeast.emotion";
    private static final String K_ACCUM = "divinebeast.emotion_accum";
    private static final String K_POINTS = "divinebeast.skill_points";
    private static final String K_REAL = "divinebeast.skill_real";
    private static final String K_VOID = "divinebeast.skill_void";
    private static final String K_REVIVE_CD = "divinebeast.revive_cd";
    /** 『祂』的注视（时间机器无限跳跃时 1% 获得；死亡前永久） */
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

    public static int mask(Player player, int tree) {
        return player.getPersistentData().getInt(tree == SkillTrees.REAL ? K_REAL : K_VOID);
    }

    public static boolean has(Player player, int tree, int node) {
        return (mask(player, tree) & (1 << node)) != 0;
    }

    /** 是否拥有『祂』的注视（永久，死亡后消失）。 */
    public static boolean hasGaze(Player player) {
        return player.getPersistentData().getBoolean(K_GAZE);
    }

    /** 时间机器无限跳跃时的稀有奖励：『祂』的注视。 */
    public static void grantGaze(ServerPlayer player) {
        player.getPersistentData().putBoolean(K_GAZE, true);
        player.displayClientMessage(Component.translatable("divinebeast.gaze.gain")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1.0F, 0.5F);
    }

    public static void addEmotion(Player player, float amount) {
        if (player.level().isClientSide || amount <= 0.0F) {
            return;
        }
        var data = player.getPersistentData();
        float gain = amount;
        if (has(player, SkillTrees.VOID, 5)) {
            gain *= 1.5F;   // 情绪汲取：情绪获取 +50%
        }
        float emotion = Math.min(MAX_EMOTION, data.getFloat(K_EMOTION) + gain);
        data.putFloat(K_EMOTION, emotion);
        float accum = data.getFloat(K_ACCUM) + gain;
        while (accum >= EMOTION_PER_POINT) {
            accum -= EMOTION_PER_POINT;
            data.putInt(K_POINTS, data.getInt(K_POINTS) + 1);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("skill.divinebeast.point_gain")
                        .withStyle(ChatFormatting.LIGHT_PURPLE), false);
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.3F);
            }
        }
        data.putFloat(K_ACCUM, accum);
    }

    public static void addSkillPoints(Player player, int points) {
        if (player.level().isClientSide || points <= 0) {
            return;
        }
        var data = player.getPersistentData();
        data.putInt(K_POINTS, data.getInt(K_POINTS) + points);
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("skill.divinebeast.point_item", points)
                    .withStyle(ChatFormatting.AQUA), false);
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.6F);
        }
    }

    /** 客户端请求加点。 */
    public static void tryUnlock(ServerPlayer player, int tree, int node) {
        if (tree != SkillTrees.REAL && tree != SkillTrees.VOID) {
            return;
        }
        if (node < 0 || node >= SkillTrees.NODES) {
            return;
        }
        var data = player.getPersistentData();
        int current = mask(player, tree);
        if ((current & (1 << node)) != 0) {
            return;
        }
        int points = data.getInt(K_POINTS);
        if (points <= 0) {
            player.displayClientMessage(Component.translatable("skill.divinebeast.no_point")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        data.putInt(K_POINTS, points - 1);
        data.putInt(tree == SkillTrees.REAL ? K_REAL : K_VOID, current | (1 << node));
        refreshAttributes(player);
        player.displayClientMessage(Component.translatable("skill.divinebeast.unlocked",
                Component.translatable(SkillTrees.NAME_KEYS[tree][node]))
                .withStyle(ChatFormatting.GOLD), false);
        sync(player);
    }

    /** 重新计算技能带来的属性加成（固定值 + 百分比，两者一起生效）。 */
    public static void refreshAttributes(Player player) {
        int real = mask(player, SkillTrees.REAL);
        int vo = mask(player, SkillTrees.VOID);
        apply(player, Attributes.MAX_HEALTH, "real_hp",
                (real & 1) != 0 ? 10.0D : 0.0D, (real & 1) != 0 ? 0.20D : 0.0D);
        apply(player, Attributes.MAX_HEALTH, "void_hp",
                (vo & 8) != 0 ? 10.0D : 0.0D, (vo & 8) != 0 ? 0.20D : 0.0D);
        apply(player, Attributes.ARMOR, "real_armor",
                (real & 2) != 0 ? 10.0D : 0.0D, (real & 2) != 0 ? 0.20D : 0.0D);
        apply(player, Attributes.ATTACK_DAMAGE, "void_atk_a",
                (vo & 1) != 0 ? 6.0D : 0.0D, (vo & 1) != 0 ? 0.15D : 0.0D);
        apply(player, Attributes.ATTACK_DAMAGE, "void_atk_b",
                (vo & 16) != 0 ? 10.0D : 0.0D, (vo & 16) != 0 ? 0.25D : 0.0D);
        apply(player, Attributes.KNOCKBACK_RESISTANCE, "real_kb",
                (real & 32) != 0 ? 0.5D : 0.0D, (real & 32) != 0 ? 0.30D : 0.0D);
    }

    /** 同时挂固定值（ADDITION）与百分比（MULTIPLY_TOTAL）两种修饰符。 */
    private static void apply(Player player, Attribute attribute, String key,
                              double flat, double percent) {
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
            instance.addPermanentModifier(new AttributeModifier(flatId, "divinebeast_skill_" + key + "_flat",
                    flat, AttributeModifier.Operation.ADDITION));
        }
        if (Math.abs(percent) > 1.0E-6D) {
            instance.addPermanentModifier(new AttributeModifier(percentId, "divinebeast_skill_" + key + "_pct",
                    percent, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static UUID uuid(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    public static void sync(ServerPlayer player) {
        Networking.sendToPlayer(player, new SkillSyncMessage(
                Math.round(emotionOf(player)), Math.round(MAX_EMOTION),
                pointsOf(player), mask(player, SkillTrees.REAL), mask(player, SkillTrees.VOID),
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
        int tick = player.tickCount;
        if (tick % 10 == 0) {
            sync(player);
        }
        if (tick % 20 == 0) {
            // 情绪越高，自身数值越高（固定值 + 百分比一起增加）
            float emotion = emotionOf(player);
            double ratio = Math.min(1.0D, emotion / MAX_EMOTION);
            apply(player, Attributes.ATTACK_DAMAGE, "emotion_atk",
                    ratio * 12.0D, ratio * 0.25D);
            apply(player, Attributes.ARMOR, "emotion_armor",
                    ratio * 10.0D, ratio * 0.25D);
            apply(player, Attributes.MAX_HEALTH, "emotion_hp",
                    ratio * 10.0D, ratio * 0.20D);
            // 『祂』的注视：攻击与生命上限各 +15%
            double gaze = hasGaze(player) ? 0.15D : 0.0D;
            apply(player, Attributes.ATTACK_DAMAGE, "gaze_atk", 0.0D, gaze);
            apply(player, Attributes.MAX_HEALTH, "gaze_hp", 0.0D, gaze);
        }
        if (tick % 40 == 0) {
            // 情绪缓慢衰减
            float emotion = emotionOf(player);
            if (emotion > 0.0F) {
                player.getPersistentData().putFloat(K_EMOTION, Math.max(0.0F, emotion - 1.0F));
            }
            // 自动回血（实界节点 3）
            if (has(player, SkillTrees.REAL, 3) && player.getHealth() < player.getMaxHealth()) {
                player.heal(2.0F);
            }
        }
    }

    private static void onHurt(LivingHurtEvent event) {
        // 玩家作为攻击者：情绪、吸血、虚界情绪增伤
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) {
            addEmotion(attacker, 1.0F);
            if (has(attacker, SkillTrees.VOID, 2)) {
                attacker.heal(event.getAmount() * 0.30F);
            }
            if (has(attacker, SkillTrees.VOID, 1)) {
                float bonus = emotionOf(attacker) / MAX_EMOTION * 1.5F;
                event.setAmount(event.getAmount() * (1.0F + bonus));
            }
            if (has(attacker, SkillTrees.VOID, 7) && emotionOf(attacker) >= MAX_EMOTION * 0.5F) {
                event.setAmount(event.getAmount() * 1.5F);   // 情绪爆发
            }
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        addEmotion(player, 3.0F);
        // 闪避：实界节点 4（25%）/ 虚界节点 6（20%）
        double dodge = 0.0D;
        if (has(player, SkillTrees.REAL, 4)) {
            dodge += 0.25D;
        }
        if (has(player, SkillTrees.VOID, 6)) {
            dodge += 0.20D;
        }
        if (dodge > 0.0D && player.getRandom().nextDouble() < dodge) {
            event.setCanceled(true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.8F);
            if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        player.getX(), player.getY() + 1.0D, player.getZ(), 10,
                        0.3D, 0.3D, 0.3D, 0.02D);
            }
            return;
        }
        // 受伤回血：实界节点 2（4 点）与节点 6（再 +8）
        float heal = 0.0F;
        if (has(player, SkillTrees.REAL, 2)) {
            heal += 4.0F;
        }
        if (has(player, SkillTrees.REAL, 6)) {
            heal += 8.0F;
        }
        if (heal > 0.0F) {
            player.heal(heal);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        // 击杀者情绪
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            addEmotion(killer, 12.0F);
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide) {
            return;
        }
        // 死亡复生：实界线节点 7
        boolean reviveNode = has(player, SkillTrees.REAL, 7);
        if (!reviveNode) {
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
