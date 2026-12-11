package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.skill.FactionSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 阵营祭品：右键使用增加对应阵营声望（神话族 / 智械 / 异族）。 */
public class FactionOfferingItem extends Item {

    private final int faction;
    private final int amount;

    public FactionOfferingItem(int faction, int amount) {
        super(new Item.Properties().stacksTo(16));
        this.faction = faction;
        this.amount = amount;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            FactionSystem.addRep(serverPlayer, this.faction, this.amount);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.success(stack);
    }
}
