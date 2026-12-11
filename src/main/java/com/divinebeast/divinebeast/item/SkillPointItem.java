package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.skill.SkillSystem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 虚粒 / 实粒及其上位物品：右键食用可换取技能点（同时仍可作为合成材料）。
 */
public class SkillPointItem extends Item {

    private final int points;

    public SkillPointItem(int points) {
        super(new Item.Properties());
        this.points = points;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            SkillSystem.addSkillPoints(player, points);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.success(stack);
    }
}
