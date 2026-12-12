package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.WisdomGod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** 智慧：蓝白专属皮肤，体型 1.2×。 */
public class WisdomGodRenderer extends LivingEntityRenderer<WisdomGod, PlayerModel<WisdomGod>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("divinebeast", "textures/entity/wisdom_god.png");

    public WisdomGodRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.6F);
        this.addLayer(new BossEyesLayer<WisdomGod, PlayerModel<WisdomGod>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(WisdomGod entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(WisdomGod entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.2F, 1.2F, 1.2F);
    }

    @Override
    protected int getBlockLightLevel(WisdomGod entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
