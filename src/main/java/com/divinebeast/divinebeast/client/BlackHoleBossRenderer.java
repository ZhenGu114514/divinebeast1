package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.BlackHoleBoss;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 原初黑洞意识渲染器（Steve 模型风格）。 */
public class BlackHoleBossRenderer extends LivingEntityRenderer<BlackHoleBoss, PlayerModel<BlackHoleBoss>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/entity/player/wide/steve.png");

    public BlackHoleBossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.7F);
    }

    @Override
    public ResourceLocation getTextureLocation(BlackHoleBoss entity) {
        return TEXTURE;
    }
}
