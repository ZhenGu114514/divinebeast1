package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.boss.PillarStages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 银之匙：黑曜石 + 钻石合成。
 *
 * <p>右键召唤三柱神之二「智慧」（需先依次击败混沌与生命）。召唤成功后消耗一把。
 */
public class SilverKeyItem extends Item {

    public SilverKeyItem() {
        super(new Item.Properties().stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        if (PillarStages.trySummonWisdom(serverPlayer)) {
            if (!serverPlayer.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.success(stack);
    }
}
