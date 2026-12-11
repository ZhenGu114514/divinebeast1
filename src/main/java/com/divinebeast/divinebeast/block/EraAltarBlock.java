package com.divinebeast.divinebeast.block;

import com.divinebeast.divinebeast.item.ModItems;
import com.divinebeast.divinebeast.world.EraSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 纪元祭坛：手持「纪元残页」右键献祭，5 页推进一个纪元。 */
public class EraAltarBlock extends Block {

    public EraAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.CONSUME;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.isEmpty() && stack.is(ModItems.ERA_PAGE.get())) {
            if (EraSystem.offerPage(serverPlayer) && !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            return InteractionResult.CONSUME;
        }
        serverPlayer.displayClientMessage(Component.translatable("divinebeast.era.status",
                        Component.translatable("divinebeast.era." + EraSystem.era(serverPlayer)),
                        EraSystem.progress(serverPlayer), 5)
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return InteractionResult.CONSUME;
    }
}
