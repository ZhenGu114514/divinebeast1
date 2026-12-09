package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务端 → 客户端：某个 boss 的场地坐标。
 *
 * <p>罗盘 HUD 需要"拿着就能看到坐标与距离"，所以服务端在玩家登录、以及场地选址确定时
 * 把三个维度各自的选址推给客户端（客户端缓存到
 * {@link com.divinebeast.divinebeast.client.ClientArenaInfo}）。
 */
public class ArenaInfoMessage {

    private final int kind;
    private final boolean chosen;
    private final String dimension;
    private final int x;
    private final int z;

    public ArenaInfoMessage(int kind, boolean chosen, String dimension, int x, int z) {
        this.kind = kind;
        this.chosen = chosen;
        this.dimension = dimension;
        this.x = x;
        this.z = z;
    }

    public static void encode(ArenaInfoMessage message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.kind);
        buffer.writeBoolean(message.chosen);
        buffer.writeUtf(message.dimension);
        buffer.writeInt(message.x);
        buffer.writeInt(message.z);
    }

    public static ArenaInfoMessage decode(FriendlyByteBuf buffer) {
        return new ArenaInfoMessage(buffer.readVarInt(), buffer.readBoolean(),
                buffer.readUtf(), buffer.readInt(), buffer.readInt());
    }

    public static void handle(ArenaInfoMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.divinebeast.divinebeast.client.ClientArenaInfo.accept(
                        message.kind, message.chosen, message.dimension, message.x, message.z)));
        context.setPacketHandled(true);
    }
}
