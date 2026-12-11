package com.divinebeast.divinebeast.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/** 「旋转」附魔的战斗结算：额外伤害 + 旋转粒子。 */
public final class RotationHandler {

    private RotationHandler() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(RotationHandler::onHurt);
    }

    private static void onHurt(LivingHurtEvent event) {
        Entity source = event.getSource().getEntity();
        if (!(source instanceof LivingEntity attacker)) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        int level = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ROTATION.get(), weapon);
        if (level <= 0) {
            return;
        }
        // 旋转适性：额外伤害随附魔等级上升
        event.setAmount(event.getAmount() + level * 1.5F);
        if (attacker.level() instanceof ServerLevel serverLevel) {
            LivingEntity target = event.getEntity();
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    2 + level, 0.3D, 0.3D, 0.3D, 0.0D);
        }
    }
}
