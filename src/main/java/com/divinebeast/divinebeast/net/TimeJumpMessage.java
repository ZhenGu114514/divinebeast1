package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端 → 服务端：请求一次时间跳跃。 */
public class TimeJumpMessage {

    public TimeJumpMessage() {
    }

    public static void encode(TimeJumpMessage message, FriendlyByteBuf buffer) {
    }

    public static TimeJumpMessage decode(FriendlyByteBuf buffer) {
        return new TimeJumpMessage();
    }

    public static void handle(TimeJumpMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                com.divinebeast.divinebeast.world.TimeMachineSystem.tryJump(player);
            }
        });
        context.setPacketHandled(true);
    }
}
