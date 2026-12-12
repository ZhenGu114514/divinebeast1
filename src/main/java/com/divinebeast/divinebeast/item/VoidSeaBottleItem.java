package com.divinebeast.divinebeast.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * 第 27 批：虚之海之瓶改为有耐久的道具。
 *
 * <p>8 点耐久，每次用于"死亡进入虚界"时消耗 1 点；耐久耗尽后瓶子碎裂。
 * 因为有耐久，所以可以正常附魔：
 * <ul>
 *   <li><b>耐久（Unbreaking）</b>：按原版概率减免消耗；</li>
 *   <li><b>经验修补（Mending）</b>：拾取经验时修复；</li>
 *   <li>附魔台/铁砧可用（附魔性 10）。</li>
 * </ul>
 */
public class VoidSeaBottleItem extends Item {

    public VoidSeaBottleItem() {
        super(new Item.Properties().stacksTo(1).durability(8));
    }

    /** 附魔性：让附魔台能提供耐久 / 经验修补等 BREAKABLE 类附魔。 */
    @Override
    public int getEnchantmentValue() {
        return 10;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getMaxStackSize() == 1;
    }

    /** 只允许对"可损坏物品"生效的附魔（耐久 / 经验修补等），避免奇怪的工具附魔。 */
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        if (enchantment.category == EnchantmentCategory.BREAKABLE) {
            return true;
        }
        return super.canApplyAtEnchantingTable(stack, enchantment);
    }
}
