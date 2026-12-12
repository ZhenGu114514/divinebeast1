package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.MirrorBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 镜像主角：暗色专属皮肤，体型 1.0×。 */
public class MirrorBossRenderer extends LivingEntityRenderer<MirrorBoss, PlayerModel<MirrorBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/mirror_boss.png");

    public MirrorBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.6F);
        this.addLayer(new BossEyesLayer<MirrorBoss, PlayerModel<MirrorBoss>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(MirrorBoss entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(MirrorBoss entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.0F, 1.0F, 1.0F);
    }
}
