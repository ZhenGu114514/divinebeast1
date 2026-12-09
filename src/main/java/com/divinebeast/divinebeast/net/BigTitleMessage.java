package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务端 → 客户端：在所有人屏幕上打出一个几乎占满全屏的白色粗体大字（『我』/『兽』/『祂』）。
 *
 * <p>{@code kind} 是 {@code DivineBoss.Kind} 的序数，客户端据此取对应 boss 的名字。
 */
public class BigTitleMessage {

    private final int kind;
    private final int ticks;

    public BigTitleMessage(int kind, int ticks) {
        this.kind = kind;
        this.ticks = ticks;
    }

    public static void encode(BigTitleMessage message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.kind);
        buffer.writeVarInt(message.ticks);
    }

    public static BigTitleMessage decode(FriendlyByteBuf buffer) {
        return new BigTitleMessage(buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(BigTitleMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.divinebeast.divinebeast.client.CinematicClient.showTitle(message.kind, message.ticks)));
        context.setPacketHandled(true);
    }
}
