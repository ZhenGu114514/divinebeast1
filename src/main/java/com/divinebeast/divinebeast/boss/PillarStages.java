package com.divinebeast.divinebeast.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 第 23 批：三柱神流程（混沌 → 生命 → 智慧 → 创生者）+ 友善状态。
 *
 * <p>挑战阶段（存在玩家持久 NBT 的 int：{@code divinebeast.pillar_stage}）：
 * <pre>
 *   0 = 尚未挑战（三柱神友善）
 *   1 = 混沌挑战中
 *   2 = 生命挑战中
 *   3 = 智慧挑战中
 *   4 = 三柱神挑战完成（友善）
 * </pre>
 *
 * <p>友善状态：
 * <ul>
 *   <li>「生命」：每次死亡进入虚界都会现身，送玩家一枚不死图腾，随后离去；</li>
 *   <li>「智慧」：用银之匙召唤时，以掉落物形式发放矿物奖励，并在 5 秒内离去。</li>
 * </ul>
 */
public final class PillarStages {

    public static final String K_CHAOS = "divinebeast.pillar_chaos";
    public static final String K_LIFE = "divinebeast.pillar_life";
    public static final String K_WISDOM = "divinebeast.pillar_wisdom";
    public static final String K_CREATOR = "divinebeast.pillar_creator";
    public static final String K_STAGE = "divinebeast.pillar_stage";

    /** 挑战阶段常量：0 未开始（友善）/ 1 混沌 / 2 生命 / 3 智慧 / 4 已完成（友善） */
    public static final int STAGE_NONE = 0;
    public static final int STAGE_CHAOS = 1;
    public static final int STAGE_LIFE = 2;
    public static final int STAGE_WISDOM = 3;
    public static final int STAGE_DONE = 4;

    private PillarStages() {
    }

    public static int stage(Player player) {
        return player.getPersistentData().getInt(K_STAGE);
    }

    public static void setStage(Player player, int stage) {
        player.getPersistentData().putInt(K_STAGE, stage);
    }

    public static boolean has(Player player, String key) {
        return player.getPersistentData().getBoolean(key);
    }

    public static void flag(Player player, String key) {
        player.getPersistentData().putBoolean(key, true);
    }

    // ------------------------------------------------------------------
    // 矿物礼物
    // ------------------------------------------------------------------

    /** 以掉落物形式在玩家脚边发放：除铜矿外所有矿物块各两组。 */
    public static void dropMinerals(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        var blocks = new net.minecraft.world.level.block.Block[]{
                Blocks.COAL_BLOCK, Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK,
                Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK, Blocks.LAPIS_BLOCK,
                Blocks.REDSTONE_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.AMETHYST_BLOCK,
                Blocks.NETHERITE_BLOCK
        };
        for (var block : blocks) {
            for (int stack = 0; stack < 2; stack++) {
                ItemStack gift = new ItemStack(block, 64);
                ItemEntity entity = new ItemEntity(level,
                        player.getX() + (level.getRandom().nextDouble() - 0.5D) * 2.0D,
                        player.getY() + 0.5D,
                        player.getZ() + (level.getRandom().nextDouble() - 0.5D) * 2.0D,
                        gift);
                Vec3 push = new Vec3(level.getRandom().nextDouble() - 0.5D, 0.25D,
                        level.getRandom().nextDouble() - 0.5D).scale(0.25D);
                entity.setDeltaMovement(push);
                level.addFreshEntity(entity);
            }
        }
        player.displayClientMessage(Component.translatable("divinebeast.pillar.gift")
                .withStyle(ChatFormatting.GOLD), false);
    }

    // ------------------------------------------------------------------
    // 生成
    // ------------------------------------------------------------------

    /** 三柱神祭品：必须在虚界使用；混沌直接出现在玩家面前并主动逼近。 */
    public static void startChallenge(ServerLevel level, ServerPlayer player) {
        if (!isVoidSea(player)) {
            player.displayClientMessage(Component.translatable("divinebeast.pillar.need_void_sea")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (has(player, K_CHAOS)) {
            player.displayClientMessage(Component.translatable("divinebeast.pillar.chaos_done")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!level.getEntitiesOfClass(ChaosGod.class,
                player.getBoundingBox().inflate(256.0D)).isEmpty()) {
            player.displayClientMessage(Component.translatable("divinebeast.pillar.chaos_here")
                    .withStyle(ChatFormatting.DARK_PURPLE), true);
            return;
        }
        double x = player.getX() + player.getLookAngle().x * 3.0D;
        double z = player.getZ() + player.getLookAngle().z * 3.0D;
        ChaosGod god = ModEntities.CHAOS_GOD.get().create(level);
        if (god == null) {
            return;
        }
        god.moveTo(x, player.getY(), z, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(god);
        setStage(player, STAGE_CHAOS);
        broadcast(level, Component.translatable("divinebeast.pillar.chaos_arrive")
                .withStyle(ChatFormatting.DARK_PURPLE));
    }

    /** 判断玩家是否在虚界维度。 */
    public static boolean isVoidSea(ServerPlayer player) {
        return player.level().dimension().location().toString().equals("divinebeast:void_sea");
    }

    /**
     * 每次死亡/进入虚界：遇见「生命」。
     * 挑战阶段（stage=2）时是敌对挑战；其它阶段（未挑战 / 已完成）为友善，
     * 赠送一枚不死图腾后离去。
     */
    public static void onEnterVoidSea(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(LifeGod.class, player.getBoundingBox().inflate(160.0D)).isEmpty()) {
            return;
        }
        boolean hostile = stage(player) == STAGE_LIFE;
        LifeGod life = ModEntities.LIFE_GOD.get().create(level);
        if (life == null) {
            return;
        }
        life.setFriendly(!hostile);
        double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
        life.moveTo(player.getX() + Math.cos(angle) * 10.0D, player.getY() + 1.0D,
                player.getZ() + Math.sin(angle) * 10.0D, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(life);
        if (hostile) {
            broadcast(level, Component.translatable("divinebeast.pillar.life_spawn")
                    .withStyle(ChatFormatting.GREEN));
            return;
        }
        // 友善：赠送一枚不死图腾
        ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
        if (!player.getInventory().add(totem)) {
            player.drop(totem, false);
        }
        player.displayClientMessage(Component.translatable("divinebeast.pillar.life_totem")
                .withStyle(ChatFormatting.GREEN), false);
        broadcast(level, Component.translatable("divinebeast.pillar.life_friendly")
                .withStyle(ChatFormatting.GREEN));
    }

    /**
     * 银之匙召唤「智慧」：
     * 挑战阶段（stage=3）时以敌对 BOSS 形式降临；
     * 其它阶段（未挑战 / 已完成）为友善，以掉落物方式发放矿物后 5 秒内离去。
     */
    public static boolean trySummonWisdom(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(WisdomGod.class,
                player.getBoundingBox().inflate(160.0D)).isEmpty()) {
            player.displayClientMessage(Component.translatable("divinebeast.pillar.wisdom_exists")
                    .withStyle(ChatFormatting.GRAY), false);
            return false;
        }
        int stage = stage(player);
        boolean hostile = stage == STAGE_WISDOM && !has(player, K_WISDOM);
        WisdomGod wisdom = ModEntities.WISDOM_GOD.get().create(level);
        if (wisdom == null) {
            return false;
        }
        wisdom.setFriendly(!hostile);
        wisdom.moveTo(player.getX() + 3.0D, player.getY(), player.getZ() + 3.0D,
                player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(wisdom);
        if (hostile) {
            broadcast(level, Component.translatable("divinebeast.pillar.wisdom_spawn")
                    .withStyle(ChatFormatting.AQUA));
            return true;
        }
        // 友善：掉落矿物奖励，5 秒内离去
        dropMinerals(player);
        broadcast(level, Component.translatable("divinebeast.pillar.wisdom_friendly")
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** 创生者：智慧被击败后，由三柱神融合而成（在智慧死亡位置附近随机生成）。 */
    public static void spawnCreator(ServerPlayer player, Vec3 deathPos) {
        if (has(player, K_CREATOR)) {
            return;
        }
        flag(player, K_CREATOR);
        ServerLevel level = player.serverLevel();
        CreatorBoss creator = ModEntities.CREATOR_BOSS.get().create(level);
        if (creator == null) {
            return;
        }
        spawnNear(level, deathPos, creator);
        broadcast(level, Component.translatable("divinebeast.pillar.creator_spawn")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
    }

    /** 在某个位置附近（半径 8 格内）随机位置生成一只 BOSS。 */
    private static void spawnNear(ServerLevel level, Vec3 pos, net.minecraft.world.entity.Mob mob) {
        net.minecraft.util.RandomSource random = level.getRandom();
        double x = pos.x + (random.nextDouble() - 0.5D) * 16.0D;
        double z = pos.z + (random.nextDouble() - 0.5D) * 16.0D;
        double y = pos.y + random.nextDouble() * 2.0D;
        mob.moveTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
    }

    // ------------------------------------------------------------------
    // 死亡
    // ------------------------------------------------------------------

    public static void onPillarDeath(ServerPlayer killer, String stageName, Vec3 deathPos) {
        ServerLevel level = killer.serverLevel();
        switch (stageName) {
            case "chaos" -> {
                flag(killer, K_CHAOS);
                setStage(killer, STAGE_LIFE);
                broadcast(level, Component.translatable("divinebeast.pillar.chaos_dead")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                LifeGod life = ModEntities.LIFE_GOD.get().create(level);
                if (life != null) {
                    life.setFriendly(false);
                    spawnNear(level, deathPos, life);
                    broadcast(level, Component.translatable("divinebeast.pillar.life_rise")
                            .withStyle(ChatFormatting.GREEN));
                }
            }
            case "life" -> {
                flag(killer, K_LIFE);
                setStage(killer, STAGE_WISDOM);
                broadcast(level, Component.translatable("divinebeast.pillar.life_dead")
                        .withStyle(ChatFormatting.GREEN));
                WisdomGod wisdom = ModEntities.WISDOM_GOD.get().create(level);
                if (wisdom != null) {
                    wisdom.setFriendly(false);
                    spawnNear(level, deathPos, wisdom);
                    broadcast(level, Component.translatable("divinebeast.pillar.wisdom_rise")
                            .withStyle(ChatFormatting.AQUA));
                }
            }
            case "wisdom" -> {
                flag(killer, K_WISDOM);
                setStage(killer, STAGE_DONE);
                broadcast(level, Component.translatable("divinebeast.pillar.wisdom_dead")
                        .withStyle(ChatFormatting.AQUA));
                spawnCreator(killer, deathPos);
            }
            default -> {
            }
        }
    }

    public static void broadcast(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(message);
        }
    }

    /** 从伤害来源找到击杀的玩家。 */
    public static ServerPlayer killer(net.minecraft.world.damagesource.DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player) {
            return player;
        }
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                && projectile.getOwner() instanceof ServerPlayer player) {
            return player;
        }
        return null;
    }

    public static BlockPos surface(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z);
    }
}
