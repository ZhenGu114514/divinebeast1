package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.skill.SkillSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * 第 11 批：合成条件与"不消耗"处理。
 *
 * <ul>
 *   <li>「自我」法则饰品：必须先击败过镜像主角（{@code divinebeast.killed_mirror}）才能合成；</li>
 *   <li>「本心」：必须先拥有『祂』的注视（{@code divinebeast.gaze}）才能合成；
 *       成功合成时<b>退还超脱之证</b>（配方保留该物品但不消耗）；</li>
 *   <li>「救赎」：合成时<b>退还乐土钥匙</b>（不消耗）。</li>
 * </ul>
 */
public final class CraftingGateSystem {

    private CraftingGateSystem() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(CraftingGateSystem::onCrafted);
    }

    private static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack crafted = event.getCrafting();
        if (crafted.isEmpty()) {
            return;
        }
        if (crafted.is(ModItems.SELF.get())) {
            if (!player.getPersistentData().getBoolean("divinebeast.killed_mirror")) {
                removeCrafted(player, ModItems.SELF.get());
                refund(player, Items.ECHO_SHARD, 3);
                refund(player, Items.IRON_INGOT, 2);
                refund(player, Items.ENCHANTED_BOOK, 1);
                refund(player, ModItems.REAL_PARTICLE.get(), 1);
                player.displayClientMessage(Component.translatable("divinebeast.craft.self_need_mirror")
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
        }
        if (crafted.is(ModItems.TRUE_HEART.get())) {
            if (!SkillSystem.hasGaze(player)) {
                removeCrafted(player, ModItems.TRUE_HEART.get());
                refund(player, ModItems.GRIEF.get(), 1);
                refund(player, ModItems.PAIN.get(), 1);
                refund(player, ModItems.TRANSCENDENCE_PROOF.get(), 1);
                player.displayClientMessage(Component.translatable("divinebeast.craft.need_gaze")
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            refund(player, ModItems.TRANSCENDENCE_PROOF.get(), 1);
            player.displayClientMessage(Component.translatable("divinebeast.craft.keep_proof")
                    .withStyle(ChatFormatting.GOLD), true);
        }
        if (crafted.is(ModItems.REDEMPTION.get())) {
            refund(player, ModItems.PARADISE_KEY.get(), 1);
            player.displayClientMessage(Component.translatable("divinebeast.craft.keep_key")
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** 从背包里移除刚合成的一件物品（用于拦截不合条件的合成）。 */
    private static void removeCrafted(ServerPlayer player, Item item) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(item)) {
                stack.shrink(1);
                return;
            }
        }
    }

    private static void refund(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }
}
