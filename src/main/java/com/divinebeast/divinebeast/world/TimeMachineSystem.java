package com.divinebeast.divinebeast.world;

import com.divinebeast.divinebeast.block.ModBlocks;
import com.divinebeast.divinebeast.boss.MirrorBoss;
import com.divinebeast.divinebeast.boss.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 第 5 批：时间机器 —— 多方块结构 + 每轮回 10 次跳跃 + 第 10 次跳跃后镜像主角出现。
 *
 * <p>结构：1 个「时间核心」+ 上下左右 4 个「时间跳板」（同一高度）。
 * 每次跳跃把玩家送往本维度随机 3000 格内的地表并给予短时增益。
 */
public final class TimeMachineSystem {

    public static final int MAX_JUMPS = 10;
    private static final String K_JUMPS = "divinebeast.time_jumps";
    private static final String K_UNLIMITED = "divinebeast.unlimited_jumps";

    private TimeMachineSystem() {
    }

    public static int jumps(Player player) {
        return player.getPersistentData().getInt(K_JUMPS);
    }

    /** 是否已被奇点核心改写成无限跳跃。 */
    public static boolean unlimited(Player player) {
        return player.getPersistentData().getBoolean(K_UNLIMITED);
    }

    /** 消耗奇点核心：时间机器对该玩家永久无限跳跃。 */
    public static void grantUnlimited(ServerPlayer player) {
        player.getPersistentData().putBoolean(K_UNLIMITED, true);
        com.divinebeast.divinebeast.skill.AdvancementSystem.award(player, "unlimited_jumps");
        player.displayClientMessage(Component.translatable("divinebeast.time.unlimited_on")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    /** 是否是完整的机器结构。 */
    public static boolean isValidMachine(Level level, BlockPos core) {
        if (!level.getBlockState(core).is(ModBlocks.TIME_CORE.get())) {
            return false;
        }
        BlockPos north = core.relative(Direction.NORTH);
        BlockPos south = core.relative(Direction.SOUTH);
        BlockPos east = core.relative(Direction.EAST);
        BlockPos west = core.relative(Direction.WEST);
        return level.getBlockState(north).is(ModBlocks.TIME_PLATFORM.get())
                && level.getBlockState(south).is(ModBlocks.TIME_PLATFORM.get())
                && level.getBlockState(east).is(ModBlocks.TIME_PLATFORM.get())
                && level.getBlockState(west).is(ModBlocks.TIME_PLATFORM.get());
    }

    /** 玩家附近（10 格内）是否有完整的时间机器。 */
    public static boolean nearMachine(Level level, BlockPos playerPos) {
        for (BlockPos pos : BlockPos.betweenClosed(playerPos.offset(-10, -5, -10),
                playerPos.offset(10, 5, 10))) {
            if (isValidMachine(level, pos)) {
                return true;
            }
        }
        return false;
    }

    /** 服务端右键提示（客户端只负责打开界面）。 */
    public static void remindSettings(Player player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (nearMachine(level, player.blockPosition())) {
            player.displayClientMessage(Component.translatable("divinebeast.time.ready",
                    jumps(player), MAX_JUMPS).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        } else {
            player.displayClientMessage(Component.translatable("divinebeast.time.incomplete")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    /** 客户端请求一次时间跳跃。 */
    public static void tryJump(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!nearMachine(level, player.blockPosition())) {
            player.displayClientMessage(Component.translatable("divinebeast.time.incomplete")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        int used = jumps(player);
        if (used >= MAX_JUMPS && !unlimited(player)) {
            player.displayClientMessage(Component.translatable("divinebeast.time.exhausted")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        used++;
        player.getPersistentData().putInt(K_JUMPS, used);
        double x = player.getX() + (player.getRandom().nextDouble() - 0.5D) * 6000.0D;
        double z = player.getZ() + (player.getRandom().nextDouble() - 0.5D) * 6000.0D;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) x, (int) z) + 1;
        player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1));
        player.displayClientMessage(Component.translatable("divinebeast.time.jump", used, MAX_JUMPS)
                .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.8F, 0.8F);
        // 每次时间跳跃都会让纪元祭坛的进度回退一步
        if (com.divinebeast.divinebeast.world.EraData.get(level).regress()) {
            player.displayClientMessage(Component.translatable("divinebeast.time.era_regress")
                    .withStyle(ChatFormatting.GOLD), true);
        }
        if (used >= MAX_JUMPS) {
            if (used == MAX_JUMPS) {
                com.divinebeast.divinebeast.skill.AdvancementSystem.award(player, "ten_jumps");
            }
            spawnMirror(player, level);
        }
        if (unlimited(player)) {
            // 无限跳跃时：每次跳跃 1% 概率获得『祂』的注视
            if (player.getRandom().nextDouble() < 0.01D) {
                com.divinebeast.divinebeast.skill.SkillSystem.grantGaze(player);
            }
            player.displayClientMessage(Component.translatable("divinebeast.time.unlimited_jump")
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }

    private static void spawnMirror(ServerPlayer player, ServerLevel level) {
        MirrorBoss boss = ModEntities.MIRROR_BOSS.get().create(level);
        if (boss == null) {
            return;
        }
        boss.moveTo(player.getX() + 3.0D, player.getY(), player.getZ() + 3.0D,
                player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(boss);
        level.players().forEach(p -> p.sendSystemMessage(
                Component.translatable("divinebeast.time.mirror").withStyle(ChatFormatting.DARK_PURPLE)));
    }
}
