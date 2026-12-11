package com.divinebeast.divinebeast.block;

import com.divinebeast.divinebeast.world.TimeMachineSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * 时间核心（多方块中心）：右键打开时间跳跃界面。
 *
 * <p>多方块结构：1 个时间核心 + 上下左右 4 个时间跳板（同一高度）。
 * 跳跃逻辑见 {@link TimeMachineSystem}。
 */
public class TimeCoreBlock extends Block {

    public TimeCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        boolean holdingCore = player.getItemInHand(hand).is(
                com.divinebeast.divinebeast.item.ModItems.SINGULARITY_CORE.get());
        if (level.isClientSide) {
            if (!holdingCore) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> com.divinebeast.divinebeast.client.TimeJumpClient::open);
            }
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return InteractionResult.CONSUME;
        }
        // 手持奇点核心右键：把时间机器改写成无限跳跃
        if (holdingCore) {
            if (!serverPlayer.getAbilities().instabuild) {
                player.getItemInHand(hand).shrink(1);
            }
            TimeMachineSystem.grantUnlimited(serverPlayer);
            return InteractionResult.CONSUME;
        }
        TimeMachineSystem.remindSettings(player);
        return InteractionResult.CONSUME;
    }
}
