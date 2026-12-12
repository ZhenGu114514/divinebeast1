package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.boss.ModEntities;
import com.divinebeast.divinebeast.world.EraData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 第 7 批：终局 BOSS 召唤物。
 * <ul>
 *   <li>tier 0 奇点信标 → 原初黑洞意识</li>
 *   <li>tier 1 超脱信标 → 超脱者（消耗 1 奇点核心）</li>
 *   <li>tier 2 至高信标 → 至高神（必须处于毁灭纪元）</li>
 * </ul>
 */
public class BossSummonItem extends Item {

    private final int tier;

    public BossSummonItem(int tier) {
        super(new Item.Properties().stacksTo(1));
        this.tier = tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        Monster boss;
        if (this.tier == 0) {
            boss = ModEntities.BLACK_HOLE_BOSS.get().create(serverLevel);
        } else if (this.tier == 1) {
            if (!consume(serverPlayer, ModItems.SINGULARITY_CORE.get())) {
                serverPlayer.displayClientMessage(Component.translatable(
                                "divinebeast.summon.need_singularity")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.success(stack);
            }
            boss = ModEntities.TRANSCENDER_BOSS.get().create(serverLevel);
        } else {
            if (EraData.get(serverLevel).era() < EraData.MAX_ERA) {
                serverPlayer.displayClientMessage(Component.translatable(
                                "divinebeast.summon.need_destruction_era")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.success(stack);
            }
            boss = ModEntities.SUPREME_BOSS.get().create(serverLevel);
        }
        if (boss == null) {
            return InteractionResultHolder.success(stack);
        }
        // 面向玩家、站在玩家侧前方；防止召唤在高空直接坠落/摔死而"看不到模型"
        boss.moveTo(serverPlayer.getX() + 3.0D, serverPlayer.getY(), serverPlayer.getZ() + 3.0D,
                serverPlayer.getYRot() + 180.0F, 0.0F);
        boss.setPersistenceRequired();
        boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.SLOW_FALLING, 30 * 20, 0, false, false, false));
        serverLevel.addFreshEntity(boss);
        // 提示召唤成功 + 坐标，避免"召唤了但找不到"
        serverPlayer.displayClientMessage(Component.translatable("divinebeast.summon.spawned",
                        boss.getDisplayName(),
                        (int) boss.getX(), (int) boss.getY(), (int) boss.getZ())
                .withStyle(ChatFormatting.GOLD), false);
        // 召唤特效：一圈粒子，方便定位
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                boss.getX(), boss.getY() + 1.0D, boss.getZ(), 40, 1.0D, 1.5D, 1.0D, 0.05D);
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.success(stack);
    }

    private static boolean consume(ServerPlayer player, Item item) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(item)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
