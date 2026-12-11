package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端 → 服务端：请求在指定技能树（0 实 / 1 虚）解锁指定节点。 */
public class SkillSpendMessage {

    private final int tree;
    private final int node;

    public SkillSpendMessage(int tree, int node) {
        this.tree = tree;
        this.node = node;
    }

    public static void encode(SkillSpendMessage message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.tree);
        buffer.writeVarInt(message.node);
    }

    public static SkillSpendMessage decode(FriendlyByteBuf buffer) {
        return new SkillSpendMessage(buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(SkillSpendMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                com.divinebeast.divinebeast.skill.SkillSystem.tryUnlock(player, message.tree, message.node);
            }
        });
        context.setPacketHandled(true);
    }
}
