package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.MirrorBoss;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 镜像主角渲染器：跟随本模组 boss 的 Steve 模型风格。 */
public class MirrorBossRenderer extends LivingEntityRenderer<MirrorBoss, PlayerModel<MirrorBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/entity/player/wide/steve.png");

    public MirrorBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(MirrorBoss entity) {
        return TEXTURE;
    }
}
