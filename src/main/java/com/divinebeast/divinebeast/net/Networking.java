package com.divinebeast.divinebeast.net;

import com.divinebeast.divinebeast.DivineBeastMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 简单网络通道：C 键开关 + 证悟死亡抉择界面。
 * 本类不引用 Curios，任何环境下都安全。
 */
public final class Networking {

    private static final String PROTOCOL_VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DivineBeastMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int nextId = 0;

    private Networking() {
    }

    public static void register() {
        CHANNEL.registerMessage(nextId++, ToggleRespawnMessage.class,
                ToggleRespawnMessage::encode,
                ToggleRespawnMessage::decode,
                ToggleRespawnMessage::handle);
        CHANNEL.registerMessage(nextId++, AscensionScreenMessage.class,
                AscensionScreenMessage::encode,
                AscensionScreenMessage::decode,
                AscensionScreenMessage::handle);
        CHANNEL.registerMessage(nextId++, AscensionChoiceMessage.class,
                AscensionChoiceMessage::encode,
                AscensionChoiceMessage::decode,
                AscensionChoiceMessage::handle);
        CHANNEL.registerMessage(nextId++, ToggleSpeedMessage.class,
                ToggleSpeedMessage::encode,
                ToggleSpeedMessage::decode,
                ToggleSpeedMessage::handle);
        CHANNEL.registerMessage(nextId++, ToggleBeaconMessage.class,
                ToggleBeaconMessage::encode,
                ToggleBeaconMessage::decode,
                ToggleBeaconMessage::handle);
        CHANNEL.registerMessage(nextId++, ToggleKillMessage.class,
                ToggleKillMessage::encode,
                ToggleKillMessage::decode,
                ToggleKillMessage::handle);
        CHANNEL.registerMessage(nextId++, ItemCopyMessage.class,
                ItemCopyMessage::encode,
                ItemCopyMessage::decode,
                ItemCopyMessage::handle);
        // 中立 boss 的交易界面：S2C 打开 + C2S 结算
        CHANNEL.registerMessage(nextId++, OpenBossTradeMessage.class,
                OpenBossTradeMessage::encode,
                OpenBossTradeMessage::decode,
                OpenBossTradeMessage::handle);
        CHANNEL.registerMessage(nextId++, BossTradeRequestMessage.class,
                BossTradeRequestMessage::encode,
                BossTradeRequestMessage::decode,
                BossTradeRequestMessage::handle);
        // 罗盘 HUD 需要的场地坐标 + 召唤演出（画面抖动 / 全屏大字）
        CHANNEL.registerMessage(nextId++, ArenaInfoMessage.class,
                ArenaInfoMessage::encode,
                ArenaInfoMessage::decode,
                ArenaInfoMessage::handle);
        CHANNEL.registerMessage(nextId++, ShakeScreenMessage.class,
                ShakeScreenMessage::encode,
                ShakeScreenMessage::decode,
                ShakeScreenMessage::handle);
        CHANNEL.registerMessage(nextId++, BigTitleMessage.class,
                BigTitleMessage::encode,
                BigTitleMessage::decode,
                BigTitleMessage::handle);
        CHANNEL.registerMessage(nextId++, CircleRenderMessage.class,
                CircleRenderMessage::encode,
                CircleRenderMessage::decode,
                CircleRenderMessage::handle);
        CHANNEL.registerMessage(nextId++, SkillSyncMessage.class,
                SkillSyncMessage::encode,
                SkillSyncMessage::decode,
                SkillSyncMessage::handle);
        CHANNEL.registerMessage(nextId++, SkillSpendMessage.class,
                SkillSpendMessage::encode,
                SkillSpendMessage::decode,
                SkillSpendMessage::handle);
        CHANNEL.registerMessage(nextId++, TimeJumpMessage.class,
                TimeJumpMessage::encode,
                TimeJumpMessage::decode,
                TimeJumpMessage::handle);
        // 第 18 批：情绪每次增减都单独通知客户端（HUD 浮动提示）
        CHANNEL.registerMessage(nextId++, EmotionChangeMessage.class,
                EmotionChangeMessage::encode,
                EmotionChangeMessage::decode,
                EmotionChangeMessage::handle);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    /** 发送到指定玩家（S2C）。 */
    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 广播给所有在线玩家（S2C）。 */
    public static void sendToAll(Object message) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), message);
    }
}
