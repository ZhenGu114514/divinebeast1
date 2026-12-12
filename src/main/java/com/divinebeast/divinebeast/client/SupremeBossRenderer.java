package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.SupremeBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 至高神：金白专属皮肤，体型 1.3×。 */
public class SupremeBossRenderer extends LivingEntityRenderer<SupremeBoss, PlayerModel<SupremeBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/supreme_boss.png");

    public SupremeBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.8F);
        this.addLayer(new BossEyesLayer<SupremeBoss, PlayerModel<SupremeBoss>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(SupremeBoss entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(SupremeBoss entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.7F, 1.7F, 1.7F);
    }

    /** 终局 BOSS 自带微弱“自发光”：黑暗中也看得清模型。 */
    @Override
    protected int getBlockLightLevel(SupremeBoss entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
