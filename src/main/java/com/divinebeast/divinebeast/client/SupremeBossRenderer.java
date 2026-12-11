package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.SupremeBoss;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 至高神渲染器（Steve 模型风格）。 */
public class SupremeBossRenderer extends LivingEntityRenderer<SupremeBoss, PlayerModel<SupremeBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/entity/player/wide/steve.png");

    public SupremeBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.8F);
    }

    @Override
    public ResourceLocation getTextureLocation(SupremeBoss entity) {
        return TEXTURE;
    }
}
