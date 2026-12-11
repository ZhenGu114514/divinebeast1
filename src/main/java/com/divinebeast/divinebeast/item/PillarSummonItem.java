package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.boss.BossArenaData;
import com.divinebeast.divinebeast.boss.ModEntities;
import com.divinebeast.divinebeast.boss.PillarGod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 三柱神祭品：三个世界的中立 boss 都被首次击败（进入交易形态）后，
 * 右键可在当前位置召唤三柱神（三阶段 BOSS）。
 */
public class PillarSummonItem extends Item {

    public PillarSummonItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        if (!allThreeDefeated(serverPlayer)) {
            serverPlayer.displayClientMessage(Component.translatable("divinebeast.pillar.summon_fail")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.success(stack);
        }
        if (!serverLevel.getEntitiesOfClass(PillarGod.class,
                serverPlayer.getBoundingBox().inflate(96.0D)).isEmpty()) {
            serverPlayer.displayClientMessage(Component.translatable("divinebeast.pillar.summon_exists")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.success(stack);
        }
        PillarGod god = ModEntities.PILLAR_GOD.get().create(serverLevel);
        if (god == null) {
            return InteractionResultHolder.success(stack);
        }
        god.moveTo(serverPlayer.getX() + 3.0D, serverPlayer.getY(), serverPlayer.getZ() + 3.0D,
                serverPlayer.getYRot(), 0.0F);
        serverLevel.addFreshEntity(god);
        serverLevel.players().forEach(p -> p.sendSystemMessage(
                Component.translatable("divinebeast.pillar.summon").withStyle(ChatFormatting.LIGHT_PURPLE)));
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.success(stack);
    }

    /** 三个维度竞技场是否都已完成（即三 boss 都被首次击败过）。 */
    private static boolean allThreeDefeated(ServerPlayer player) {
        var server = player.getServer();
        if (server == null) {
            return false;
        }
        for (var key : new net.minecraft.resources.ResourceKey[]{
                Level.OVERWORLD, Level.NETHER, Level.END}) {
            @SuppressWarnings("unchecked")
            ServerLevel target = server.getLevel((net.minecraft.resources.ResourceKey<Level>) key);
            if (target == null || !BossArenaData.of(target).pacified()) {
                return false;
            }
        }
        return true;
    }
}
