package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 服务端 → 客户端：让画面抖动 {@code ticks} tick（光柱降临阶段用）。 */
public class ShakeScreenMessage {

    private final int ticks;

    public ShakeScreenMessage(int ticks) {
        this.ticks = ticks;
    }

    public static void encode(ShakeScreenMessage message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.ticks);
    }

    public static ShakeScreenMessage decode(FriendlyByteBuf buffer) {
        return new ShakeScreenMessage(buffer.readVarInt());
    }

    public static void handle(ShakeScreenMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.divinebeast.divinebeast.client.CinematicClient.shake(message.ticks)));
        context.setPacketHandled(true);
    }
}
