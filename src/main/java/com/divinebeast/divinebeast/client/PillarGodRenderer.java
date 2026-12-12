package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.PillarGod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 三柱神：紫黑专属皮肤，体型 1.2×。 */
public class PillarGodRenderer extends LivingEntityRenderer<PillarGod, PlayerModel<PillarGod>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/pillar_god.png");

    public PillarGodRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.7F);
        this.addLayer(new BossEyesLayer<PillarGod, PlayerModel<PillarGod>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(PillarGod entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(PillarGod entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.4F, 1.4F, 1.4F);
    }
}
