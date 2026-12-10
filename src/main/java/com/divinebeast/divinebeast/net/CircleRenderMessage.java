package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务端 → 客户端：通知客户端"法阵开始/结束"，由客户端自己用发光线条绘制法阵。
 *
 * <p>这样法阵的线条不再依赖成千上万的粒子包：服务端只在开始/结束时各发一条消息，
 * 客户端每帧本地绘制，既密（0.01 格间距也能画）又完全不卡。
 */
public class CircleRenderMessage {

    private final int kind;
    private final int siteX;
    private final int siteZ;
    private final double circleY;
    private final boolean active;

    public CircleRenderMessage(int kind, int siteX, int siteZ, double circleY, boolean active) {
        this.kind = kind;
        this.siteX = siteX;
        this.siteZ = siteZ;
        this.circleY = circleY;
        this.active = active;
    }

    public static void encode(CircleRenderMessage message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.kind);
        buffer.writeInt(message.siteX);
        buffer.writeInt(message.siteZ);
        buffer.writeDouble(message.circleY);
        buffer.writeBoolean(message.active);
    }

    public static CircleRenderMessage decode(FriendlyByteBuf buffer) {
        return new CircleRenderMessage(buffer.readVarInt(), buffer.readInt(), buffer.readInt(),
                buffer.readDouble(), buffer.readBoolean());
    }

    public static void handle(CircleRenderMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.divinebeast.divinebeast.client.CircleRenderer.accept(message.kind, message.siteX,
                        message.siteZ, message.circleY, message.active)));
        context.setPacketHandled(true);
    }
}
