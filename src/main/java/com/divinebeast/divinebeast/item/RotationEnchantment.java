package com.divinebeast.divinebeast.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * 「旋转」附魔：对应世界观里"实界粒子对旋转有极强适性"。
 * 武器带此附魔时，命中会造成额外伤害（见 {@link RotationHandler}）。
 */
public class RotationEnchantment extends Enchantment {

    public RotationEnchantment() {
        super(Rarity.UNCOMMON, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinCost(int level) {
        return 5 + (level - 1) * 8;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 20;
    }
}
