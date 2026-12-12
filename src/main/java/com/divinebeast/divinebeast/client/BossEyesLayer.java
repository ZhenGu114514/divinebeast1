package com.divinebeast.divinebeast.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * BOSS 发光眼睛层（第 20 批）：在原模型上再叠一层"只含发光像素"的贴图，
 * 用 {@link RenderType#eyes} 渲染，不受光照影响 —— 黑暗中也能看到发光双眼与符文。
 */
public class BossEyesLayer<T extends LivingEntity, M extends EntityModel<T>> extends EyesLayer<T, M> {

    /** 所有 BOSS 共用一张"发光像素"贴图（64×64 玩家皮肤布局，其余像素透明）。 */
    public static final ResourceLocation GLOW =
            new ResourceLocation("divinebeast", "textures/entity/eyes/boss_glow.png");

    private final RenderType type;

    public BossEyesLayer(RenderLayerParent<T, M> parent) {
        super(parent);
        this.type = RenderType.eyes(GLOW);
    }

    @Override
    public RenderType renderType() {
        return this.type;
    }
}
