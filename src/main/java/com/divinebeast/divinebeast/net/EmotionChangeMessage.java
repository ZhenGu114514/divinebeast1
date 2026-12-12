package com.divinebeast.divinebeast.net;

import com.divinebeast.divinebeast.client.SkillClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务端 → 客户端：情绪单次变化量（每次增加/减少都发一条）。
 * 客户端在 HUD 上显示 "+X 情绪" / "-X 情绪" 的浮动提示。
 */
public class EmotionChangeMessage {

    private final float delta;

    public EmotionChangeMessage(float delta) {
        this.delta = delta;
    }

    public static void encode(EmotionChangeMessage message, FriendlyByteBuf buffer) {
        buffer.writeFloat(message.delta);
    }

    public static EmotionChangeMessage decode(FriendlyByteBuf buffer) {
        return new EmotionChangeMessage(buffer.readFloat());
    }

    public static void handle(EmotionChangeMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> SkillClient.onEmotionChange(message.delta)));
        context.setPacketHandled(true);
    }
}
