package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.ModEntities;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** 中立 boss 的客户端渲染注册（只会由 DivineBeastMod 在客户端侧调用）。 */
public final class BossClient {

    private BossClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(BossClient::onRegisterRenderers);
        // 罗盘 HUD / 光柱抖动 / 全屏大字
        CinematicClient.register();
        // 法阵：客户端自绘发光线条（不依赖粒子，零网络包）
        CircleRenderer.register();
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // 三个 boss 共用同一套 Steve 渲染，各自 new 一个实例
        event.registerEntityRenderer(ModEntities.SELF_BOSS.get(), BossRenderer::new);
        event.registerEntityRenderer(ModEntities.BEAST_BOSS.get(), BossRenderer::new);
        event.registerEntityRenderer(ModEntities.HE_BOSS.get(), BossRenderer::new);
        // 第 3 批：三柱神渲染器
        event.registerEntityRenderer(ModEntities.PILLAR_GOD.get(), PillarGodRenderer::new);
        // 第 5 批：镜像主角渲染器
        event.registerEntityRenderer(ModEntities.MIRROR_BOSS.get(), MirrorBossRenderer::new);
        // 第 7 批：原初黑洞 / 超脱者 / 至高神渲染器
        event.registerEntityRenderer(ModEntities.BLACK_HOLE_BOSS.get(), BlackHoleBossRenderer::new);
        event.registerEntityRenderer(ModEntities.TRANSCENDER_BOSS.get(), TranscenderBossRenderer::new);
        event.registerEntityRenderer(ModEntities.SUPREME_BOSS.get(), SupremeBossRenderer::new);
        // 第 22 批：三柱神新流程（混沌 / 生命 / 智慧 / 创生者）
        event.registerEntityRenderer(ModEntities.CHAOS_GOD.get(), ChaosGodRenderer::new);
        event.registerEntityRenderer(ModEntities.LIFE_GOD.get(), LifeGodRenderer::new);
        event.registerEntityRenderer(ModEntities.WISDOM_GOD.get(), WisdomGodRenderer::new);
        event.registerEntityRenderer(ModEntities.CREATOR_BOSS.get(), CreatorBossRenderer::new);
    }
}
