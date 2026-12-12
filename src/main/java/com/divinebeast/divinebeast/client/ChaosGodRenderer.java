package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.ChaosGod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 混沌：暗紫专属皮肤，体型 1.25×。 */
public class ChaosGodRenderer extends LivingEntityRenderer<ChaosGod, PlayerModel<ChaosGod>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/chaos_god.png");

    public ChaosGodRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.6F);
        this.addLayer(new BossEyesLayer<ChaosGod, PlayerModel<ChaosGod>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(ChaosGod entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(ChaosGod entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.25F, 1.25F, 1.25F);
    }

    @Override
    protected int getBlockLightLevel(ChaosGod entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
