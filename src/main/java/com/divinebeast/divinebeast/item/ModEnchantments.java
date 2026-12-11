package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.DivineBeastMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** 第 1 批新增附魔注册。 */
public final class ModEnchantments {

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(Registries.ENCHANTMENT, DivineBeastMod.MOD_ID);

    /** 旋转：命中追加伤害，并触发旋转粒子 */
    public static final RegistryObject<Enchantment> ROTATION =
            ENCHANTMENTS.register("rotation", RotationEnchantment::new);

    private ModEnchantments() {
    }

    public static void register(IEventBus modBus) {
        ENCHANTMENTS.register(modBus);
    }
}
