package com.divinebeast.divinebeast.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 第 6 批：四纪元推进。
 *
 * <p>每个纪元给全体玩家不同的全局加成：
 * <ul>
 *   <li>0 大宇宙：生命上限 +10%</li>
 *   <li>1 后大宇宙：护甲 +20%</li>
 *   <li>2 新大宇宙：攻击 +20%</li>
 *   <li>3 毁灭纪元：攻击 +40%，生命上限 -10%</li>
 * </ul>
 */
public final class EraSystem {

    private static final UUID ERA_UUID = UUID.nameUUIDFromBytes(
            "divinebeast/era".getBytes(StandardCharsets.UTF_8));

    private EraSystem() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EraSystem::onPlayerTick);
    }

    public static int era(ServerPlayer player) {
        return EraData.get(player.serverLevel()).era();
    }

    public static int progress(ServerPlayer player) {
        return EraData.get(player.serverLevel()).progress();
    }

    /** 献祭纪元残页。 */
    public static boolean offerPage(ServerPlayer player) {
        EraData data = EraData.get(player.serverLevel());
        if (data.era() >= EraData.MAX_ERA) {
            player.displayClientMessage(Component.translatable("divinebeast.era.max")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        boolean advanced = data.advance();
        if (advanced) {
            if (data.era() >= EraData.MAX_ERA) {
                com.divinebeast.divinebeast.skill.AdvancementSystem.award(player, "era_destruction");
            }
            announce(player, Component.translatable("divinebeast.era.advance",
                    Component.translatable("divinebeast.era." + data.era()))
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            for (ServerPlayer target : player.serverLevel().players()) {
                com.divinebeast.divinebeast.skill.SkillSystem.addSkillPoints(target, 2);
            }
        } else {
            player.displayClientMessage(Component.translatable("divinebeast.era.offer",
                    data.progress(), 5).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        return true;   // 残页已被接受（消耗）
    }

    private static void announce(ServerPlayer center, Component message) {
        for (ServerPlayer target : center.serverLevel().players()) {
            target.sendSystemMessage(message.copy());
        }
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 40 != 0) {
            return;
        }
        int era = era(player);
        apply(player, Attributes.MAX_HEALTH, era == 0 ? 0.10D : era == 3 ? -0.10D : 0.0D);
        apply(player, Attributes.ARMOR, era == 1 ? 0.20D : 0.0D);
        apply(player, Attributes.ATTACK_DAMAGE, era == 2 ? 0.20D : era == 3 ? 0.40D : 0.0D);
    }

    private static void apply(ServerPlayer player, net.minecraft.world.entity.ai.attributes.Attribute attribute,
                              double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(ERA_UUID);
        if (existing != null) {
            instance.removeModifier(ERA_UUID);
        }
        if (Math.abs(amount) > 1.0E-6D) {
            instance.addPermanentModifier(new AttributeModifier(ERA_UUID,
                    "divinebeast_era_" + attribute.getDescriptionId(), amount,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }
}
