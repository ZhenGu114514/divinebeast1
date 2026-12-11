package com.divinebeast.divinebeast.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 服务端 → 客户端：同步情绪 / 技能点 / 技能树掩码 / 时间跳跃次数 / 无限跳跃 / 纪元。 */
public class SkillSyncMessage {

    private final int emotion;
    private final int maxEmotion;
    private final int points;
    private final int realMask;
    private final int voidMask;
    private final int jumps;
    private final int unlimited;
    private final int era;

    public SkillSyncMessage(int emotion, int maxEmotion, int points, int realMask, int voidMask,
                            int jumps, int unlimited, int era) {
        this.emotion = emotion;
        this.maxEmotion = maxEmotion;
        this.points = points;
        this.realMask = realMask;
        this.voidMask = voidMask;
        this.jumps = jumps;
        this.unlimited = unlimited;
        this.era = era;
    }

    public static void encode(SkillSyncMessage message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.emotion);
        buffer.writeVarInt(message.maxEmotion);
        buffer.writeVarInt(message.points);
        buffer.writeVarInt(message.realMask);
        buffer.writeVarInt(message.voidMask);
        buffer.writeVarInt(message.jumps);
        buffer.writeVarInt(message.unlimited);
        buffer.writeVarInt(message.era);
    }

    public static SkillSyncMessage decode(FriendlyByteBuf buffer) {
        return new SkillSyncMessage(buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(SkillSyncMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.divinebeast.divinebeast.client.SkillClient.accept(message.emotion,
                        message.maxEmotion, message.points, message.realMask, message.voidMask,
                        message.jumps, message.unlimited != 0, message.era)));
        context.setPacketHandled(true);
    }
}
