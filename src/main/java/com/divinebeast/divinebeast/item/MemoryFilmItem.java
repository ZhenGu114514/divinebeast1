package com.divinebeast.divinebeast.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 记忆胶片：右键记录当前位置；潜行右键回到记录点。
 * 对应世界观"跨轮回保留的记忆"。
 */
public class MemoryFilmItem extends Item {

    public MemoryFilmItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        CompoundTag tag = stack.getOrCreateTag();
        if (player.isShiftKeyDown() && tag.contains("memX")) {
            ResourceLocation dimId = ResourceLocation.tryParse(tag.getString("memDim"));
            ServerLevel target = null;
            if (dimId != null && serverPlayer.getServer() != null) {
                target = serverPlayer.getServer().getLevel(
                        ResourceKey.create(Registries.DIMENSION, dimId));
            }
            if (target == null) {
                target = (ServerLevel) serverPlayer.level();
            }
            serverPlayer.teleportTo(target, tag.getDouble("memX"), tag.getDouble("memY"),
                    tag.getDouble("memZ"), serverPlayer.getYRot(), serverPlayer.getXRot());
            serverPlayer.displayClientMessage(Component.translatable("divinebeast.memory.recall")
                    .withStyle(ChatFormatting.AQUA), false);
        } else {
            tag.putString("memDim", serverPlayer.level().dimension().location().toString());
            tag.putDouble("memX", serverPlayer.getX());
            tag.putDouble("memY", serverPlayer.getY());
            tag.putDouble("memZ", serverPlayer.getZ());
            serverPlayer.displayClientMessage(Component.translatable("divinebeast.memory.save")
                    .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }
        return InteractionResultHolder.success(stack);
    }
}
