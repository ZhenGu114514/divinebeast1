package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.world.VoidSeaSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 虚界裂隙：右键进出虚之海维度。
 *
 * <p>非死亡方式进入不会附带黑暗等负面效果；离开时回到进入前的位置（没有记录则回主世界出生点）。
 */
public class VoidRiftItem extends Item {

    public VoidRiftItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (VoidSeaSystem.isInVoidSea(serverPlayer)) {
                VoidSeaSystem.leaveByItem(serverPlayer);
            } else {
                VoidSeaSystem.enterByItem(serverPlayer);
            }
            serverPlayer.getCooldowns().addCooldown(this, 60);
        }
        return InteractionResultHolder.success(stack);
    }
}
