package com.divinebeast.divinebeast.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 第 7 批第 2 部分：乐土维度。
 *
 * <p>虚之海尽头的乐土：无怪物、明亮的安全维度。用「乐土钥匙」右键进入，
 * 再右键回到进入前的位置（没有记录则回主世界出生点）。
 *
 * <p>在乐土中会获得<b>永久的乐土祝福</b>：无限飞行 + 抗性 V、生命恢复 V、伤害吸收 V、
 * 生命提升 V、力量 III、速度 III、跳跃提升 III、抗火、水下呼吸、潮涌能量 II、急迫 II、
 * 饱和 II、幸运 II 等一系列高等级正面效果（不含夜视）。离开乐土后祝福与飞行一起收回。
 */
public final class ParadiseSystem {

    public static final ResourceKey<Level> PARADISE = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation("divinebeast", "paradise"));

    private static final Map<UUID, ReturnPoint> RETURN = new HashMap<>();
    /** 当前受到乐土祝福的玩家 */
    private static final Set<UUID> BLESSED = new HashSet<>();

    /** 祝福包含的效果（除夜视外的高等级正面效果） */
    private static final MobEffect[] BLESSING_EFFECTS = {
            MobEffects.DAMAGE_RESISTANCE, MobEffects.REGENERATION, MobEffects.ABSORPTION,
            MobEffects.HEALTH_BOOST, MobEffects.DAMAGE_BOOST, MobEffects.MOVEMENT_SPEED,
            MobEffects.JUMP, MobEffects.FIRE_RESISTANCE, MobEffects.WATER_BREATHING,
            MobEffects.CONDUIT_POWER, MobEffects.DIG_SPEED, MobEffects.SATURATION, MobEffects.LUCK
    };
    /** 与上面一一对应的等级（amplifier = 等级 - 1） */
    private static final int[] BLESSING_AMPLIFIERS = {
            4, 4, 4, 4, 2, 2, 2, 0, 0, 1, 1, 2, 1
    };

    private ParadiseSystem() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(ParadiseSystem::onPlayerTick);
    }

    private static final class ReturnPoint {
        private final ServerLevel level;
        private final Vec3 pos;

        private ReturnPoint(ServerLevel level, Vec3 pos) {
            this.level = level;
            this.pos = pos;
        }
    }

    public static boolean isInParadise(Player player) {
        return player.level().dimension().equals(PARADISE);
    }

    public static void enter(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        ServerLevel paradise = server == null ? null : server.getLevel(PARADISE);
        if (paradise == null) {
            player.displayClientMessage(Component.translatable("divinebeast.paradise.no_dimension")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        RETURN.put(player.getUUID(), new ReturnPoint((ServerLevel) player.level(), player.position()));
        player.teleportTo(paradise, 0.5D, 5.0D, 0.5D, player.getYRot(), player.getXRot());
        com.divinebeast.divinebeast.skill.AdvancementSystem.award(player, "paradise");
        player.displayClientMessage(Component.translatable("divinebeast.paradise.enter")
                .withStyle(ChatFormatting.AQUA), false);
        player.displayClientMessage(Component.translatable("divinebeast.paradise.blessing")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        ReturnPoint point = RETURN.remove(player.getUUID());
        ServerLevel level = point == null ? null : point.level;
        Vec3 pos = point == null ? null : point.pos;
        if (level == null && server != null) {
            level = server.overworld();
            pos = level.getSharedSpawnPos().getCenter();
        }
        if (level == null || pos == null) {
            return;
        }
        player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
        clearBlessing(player);
        player.displayClientMessage(Component.translatable("divinebeast.paradise.leave")
                .withStyle(ChatFormatting.AQUA), false);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();
        if (isInParadise(player)) {
            if (BLESSED.add(id) || player.tickCount % 20 == 0) {
                applyBlessing(player);
            }
        } else if (BLESSED.remove(id)) {
            clearBlessing(player);
        }
    }

    private static void applyBlessing(ServerPlayer player) {
        // 无限飞行
        player.getAbilities().mayfly = true;
        player.onUpdateAbilities();
        // 无限时长的正面效果（duration = -1 表示无限）
        for (int i = 0; i < BLESSING_EFFECTS.length; i++) {
            player.addEffect(new MobEffectInstance(BLESSING_EFFECTS[i], -1,
                    BLESSING_AMPLIFIERS[i], false, false, true));
        }
    }

    private static void clearBlessing(ServerPlayer player) {
        for (MobEffect effect : BLESSING_EFFECTS) {
            player.removeEffect(effect);
        }
        if (!player.isCreative() && !player.isSpectator()) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }
}
