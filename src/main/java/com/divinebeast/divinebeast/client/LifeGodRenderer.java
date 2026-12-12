package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.LifeGod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 生命：翠绿专属皮肤，体型 1.3×。 */
public class LifeGodRenderer extends LivingEntityRenderer<LifeGod, PlayerModel<LifeGod>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/life_god.png");

    public LifeGodRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.7F);
        this.addLayer(new BossEyesLayer<LifeGod, PlayerModel<LifeGod>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(LifeGod entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(LifeGod entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.3F, 1.3F, 1.3F);
    }

    @Override
    protected int getBlockLightLevel(LifeGod entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
