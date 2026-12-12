package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.DivineBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * 第 12 批：三个中立 boss 的专属皮肤 + 体型。
 *
 * <p>贴图由构建脚本用 java.awt 绘制（64×64 玩家皮肤布局）：
 * 『我』= 土绿、『兽』= 下界红、『祂』= 末地白；
 * 体型依次放大：1.0× / 1.15× / 1.3×。
 */
public class BossRenderer extends LivingEntityRenderer<DivineBoss, PlayerModel<DivineBoss>> {

    private static final ResourceLocation SELF_TEX =
            new ResourceLocation("divinebeast", "textures/entity/self_boss.png");
    private static final ResourceLocation BEAST_TEX =
            new ResourceLocation("divinebeast", "textures/entity/beast_boss.png");
    private static final ResourceLocation HE_TEX =
            new ResourceLocation("divinebeast", "textures/entity/he_boss.png");

    public BossRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.6F);
        this.addLayer(new BossEyesLayer<DivineBoss, PlayerModel<DivineBoss>>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(DivineBoss entity) {
        return switch (entity.kind()) {
            case SELF -> SELF_TEX;
            case BEAST -> BEAST_TEX;
            default -> HE_TEX;
        };
    }

    @Override
    protected void scale(DivineBoss entity, PoseStack poseStack, float partialTick) {
        float scale = switch (entity.kind()) {
            case SELF -> 1.2F;
            case BEAST -> 1.35F;
            default -> 1.5F;
        };
        poseStack.scale(scale, scale, scale);
    }

    /** 三个中立 BOSS 自带微弱“自发光”：黑暗中也看得清。 */
    @Override
    protected int getBlockLightLevel(DivineBoss entity, net.minecraft.core.BlockPos pos) {
        return 15;
    }
}
