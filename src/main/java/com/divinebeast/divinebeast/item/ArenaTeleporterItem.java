package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.boss.BossArenaData;
import com.divinebeast.divinebeast.boss.DivineBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 三个 boss 的传送器：右键立刻传送到对应维度的竞技场。
 *
 * <p>场地还没生成时传送到"末影水晶下方 5 格的基岩平台"上方；场地已完成则传送到场地中心。
 */
public class ArenaTeleporterItem extends Item {

    private final DivineBoss.Kind kind;

    public ArenaTeleporterItem(DivineBoss.Kind kind) {
        super(new Item.Properties().stacksTo(1));
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        // 若本世界还没开启竞技场自动逻辑：这次使用传送器就为本世界开启（存档持久化），
        // 不再需要退出游戏改配置文件
        if (!com.divinebeast.divinebeast.boss.BossArena.automationEnabled(serverPlayer.serverLevel())
                || !com.divinebeast.divinebeast.boss.BossArenaData
                        .of(serverPlayer.server.overworld()).hasAutoSetting()) {
            com.divinebeast.divinebeast.boss.BossArena.setAutomationEnabled(
                    serverPlayer.serverLevel(), true);
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component
                    .translatable("divinebeast.msg.arena_auto_enabled")
                    .withStyle(net.minecraft.ChatFormatting.AQUA), false);
        }
        ServerLevel target = switch (kind) {
            case SELF -> serverPlayer.server.getLevel(Level.OVERWORLD);
            case BEAST -> serverPlayer.server.getLevel(Level.NETHER);
            case HE -> serverPlayer.server.getLevel(Level.END);
        };
        if (target == null) {
            return InteractionResultHolder.fail(stack);
        }
        BossArenaData data = BossArenaData.of(target);
        // 还没选过场地：立刻选址（同时把坐标同步给罗盘 HUD）
        com.divinebeast.divinebeast.boss.BossArena.ensureSite(target, data);
        double x = data.siteX() + 0.5D;
        double z = data.siteZ() + 0.5D;
        double y;
        if (data.isSpawned() || data.phase() == 4) {
            // 场地已经建好：直接传到场地中心
            y = Double.isNaN(data.arenaY()) ? target.getSeaLevel() + 1.0D : data.arenaY();
        } else {
            // 场地还没生成：传到水晶下方 5 格的基岩平台上方
            double crystalY = data.crystalY();
            if (Double.isNaN(crystalY) || crystalY <= 0.0D) {
                crystalY = Math.min(300.0D, target.getMaxBuildHeight() - 2.0D);
            }
            y = crystalY - 5.0D + 1.0D;
        }
        // 先同步加载目的地所在区块，避免落地瞬间服务端同时生成大量区块而卡死
        target.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        serverPlayer.teleportTo(target, x, y, z, serverPlayer.getYRot(), serverPlayer.getXRot());
        return InteractionResultHolder.success(stack);
    }
}
