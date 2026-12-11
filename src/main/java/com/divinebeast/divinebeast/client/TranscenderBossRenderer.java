package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.TranscenderBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 超脱者：银灰 + 青色专属皮肤，体型 1.1×。 */
public class TranscenderBossRenderer extends LivingEntityRenderer<TranscenderBoss, PlayerModel<TranscenderBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/transcender_boss.png");

    public TranscenderBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.7F);
    }

    @Override
    public ResourceLocation getTextureLocation(TranscenderBoss entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(TranscenderBoss entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.1F, 1.1F, 1.1F);
    }
}
