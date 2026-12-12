package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.BlackHoleBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 原初黑洞：近黑 + 紫色环纹专属皮肤，体型 1.4×。 */
public class BlackHoleBossRenderer extends LivingEntityRenderer<BlackHoleBoss, PlayerModel<BlackHoleBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/black_hole_boss.png");

    public BlackHoleBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.7F);
        this.addLayer(new BossEyesLayer<BlackHoleBoss, PlayerModel<BlackHoleBoss>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(BlackHoleBoss entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(BlackHoleBoss entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.8F, 1.8F, 1.8F);
    }

    /** 终局 BOSS 自带微弱“自发光”：黑暗中也看得清模型。 */
    @Override
    protected int getBlockLightLevel(BlackHoleBoss entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
