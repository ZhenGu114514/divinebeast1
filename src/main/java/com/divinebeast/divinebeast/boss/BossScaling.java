package com.divinebeast.divinebeast.boss;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 第 10 批：BOSS 动态强度。
 *
 * <p>周围玩家越强（攻击 + 生命上限 / 10 + 情绪 / 100），BOSS 获得的额外攻击与护甲越高，
 * 避免玩家装备『祂』『兽』系列饰品后把 BOSS 直接碾过去。
 */
public final class BossScaling {

    private static final UUID ATK_UUID = UUID.nameUUIDFromBytes(
            "divinebeast/bossscaling/atk".getBytes(StandardCharsets.UTF_8));
    private static final UUID ARMOR_UUID = UUID.nameUUIDFromBytes(
            "divinebeast/bossscaling/armor".getBytes(StandardCharsets.UTF_8));

    private BossScaling() {
    }

    public static void scale(Mob boss) {
        if (boss.level().isClientSide || boss.tickCount % 20 != 0) {
            return;
        }
        Player nearest = boss.level().getNearestPlayer(boss, 64.0D);
        if (nearest == null) {
            return;
        }
        double power = nearest.getAttributeValue(Attributes.ATTACK_DAMAGE)
                + nearest.getAttributeValue(Attributes.MAX_HEALTH) / 10.0D
                + com.divinebeast.divinebeast.skill.SkillSystem.emotionOf(nearest) / 100.0D;
        double attackBonus = Math.min(80.0D, power * 0.7D);
        double armorBonus = Math.min(40.0D, power * 0.25D);
        apply(boss, Attributes.ATTACK_DAMAGE, ATK_UUID, attackBonus);
        apply(boss, Attributes.ARMOR, ARMOR_UUID, armorBonus);
    }

    private static void apply(LivingEntity boss, Attribute attribute, UUID id, double amount) {
        AttributeInstance instance = boss.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (instance.getModifier(id) != null) {
            instance.removeModifier(id);
        }
        instance.addPermanentModifier(new AttributeModifier(id,
                "divinebeast_bossscaling_" + attribute.getDescriptionId(), amount,
                AttributeModifier.Operation.ADDITION));
    }
}
