package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.CreatorBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 创生者：三柱神融合，体型 2.0×。 */
public class CreatorBossRenderer extends LivingEntityRenderer<CreatorBoss, PlayerModel<CreatorBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/creator_boss.png");

    public CreatorBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 1.0F);
        this.addLayer(new BossEyesLayer<CreatorBoss, PlayerModel<CreatorBoss>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(CreatorBoss entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(CreatorBoss entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(2.0F, 2.0F, 2.0F);
    }

    @Override
    protected int getBlockLightLevel(CreatorBoss entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
