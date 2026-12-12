package com.divinebeast.divinebeast.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/**
 * 第 21 批：BOSS 体型/姿态差异化模型（仍基于玩家模型，不新增几何体，编译安全）。
 *
 * <p>通过改写各部位缩放与手臂姿态，让不同 BOSS 有不同剪影，而不是"换色的 Steve"：
 * <ul>
 *   <li>0 中立三 BOSS：宽肩、略厚重；</li>
 *   <li>1 至高神：大头冠 + 宽肩 + 微张双臂，金白神性姿态；</li>
 *   <li>2 镜像主角：瘦长、前倾、头小，暗影刺客感；</li>
 *   <li>3 三柱神：高瘦、头小；</li>
 *   <li>4 原初黑洞：宽厚、头大，压迫感；</li>
 *   <li>5 超脱者：修长敏捷。</li>
 * </ul>
 */
public class BossStyleModel<T extends LivingEntity> extends PlayerModel<T> {

    private final int variant;

    public BossStyleModel(ModelPart root, boolean slim, int variant) {
        super(root, slim);
        this.variant = variant;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        // 速度归一化（0~1），走路时保持差异但不过分
        float speed = Math.min(1.0F, limbSwingAmount);
        switch (this.variant) {
            case 1 -> {   // 至高神
                this.head.xScale = 1.28F;
                this.head.yScale = 1.24F;
                this.head.zScale = 1.28F;
                this.body.xScale = 1.16F;
                this.body.zScale = 1.12F;
                this.body.yScale = 1.12F;
                this.rightArm.xScale = 1.22F;
                this.rightArm.yScale = 1.10F;
                this.leftArm.xScale = 1.22F;
                this.leftArm.yScale = 1.10F;
                this.rightArm.zRot = 0.16F;
                this.leftArm.zRot = -0.16F;
                this.rightArm.xRot = -0.28F - speed * 0.4F;
                this.leftArm.xRot = -0.28F + speed * 0.4F;
                this.rightLeg.yScale = 1.08F;
                this.leftLeg.yScale = 1.08F;
            }
            case 2 -> {   // 镜像主角：瘦长暗影
                this.body.xScale = 0.70F;
                this.body.zScale = 0.58F;
                this.body.xRot = 0.08F;
                this.head.xScale = 0.88F;
                this.head.yScale = 0.94F;
                this.head.zScale = 0.88F;
                this.rightArm.xScale = 0.68F;
                this.rightArm.zScale = 0.68F;
                this.leftArm.xScale = 0.68F;
                this.leftArm.zScale = 0.68F;
                this.rightArm.zRot = 0.10F;
                this.leftArm.zRot = -0.10F;
                this.rightLeg.xScale = 0.72F;
                this.rightLeg.zScale = 0.72F;
                this.leftLeg.xScale = 0.72F;
                this.leftLeg.zScale = 0.72F;
            }
            case 3 -> {   // 三柱神：高瘦
                this.head.xScale = 0.86F;
                this.head.zScale = 0.86F;
                this.head.yScale = 0.92F;
                this.body.yScale = 1.18F;
                this.body.xScale = 0.82F;
                this.body.zScale = 0.78F;
                this.rightLeg.yScale = 1.12F;
                this.leftLeg.yScale = 1.12F;
            }
            case 4 -> {   // 原初黑洞：宽厚
                this.head.xScale = 1.18F;
                this.head.zScale = 1.18F;
                this.body.xScale = 1.28F;
                this.body.zScale = 1.20F;
                this.body.yScale = 1.06F;
                this.rightArm.xScale = 1.18F;
                this.leftArm.xScale = 1.18F;
                this.rightArm.zRot = 0.22F;
                this.leftArm.zRot = -0.22F;
            }
            case 5 -> {   // 超脱者：修长敏捷
                this.body.xScale = 0.92F;
                this.body.zScale = 0.85F;
                this.head.xScale = 0.94F;
                this.head.zScale = 0.94F;
                this.rightLeg.yScale = 1.10F;
                this.leftLeg.yScale = 1.10F;
                this.rightArm.zRot = 0.08F;
                this.leftArm.zRot = -0.08F;
            }
            default -> {  // 中立三 BOSS：略宽厚
                this.body.xScale = 1.08F;
                this.body.zScale = 1.04F;
                this.head.xScale = 1.06F;
                this.head.zScale = 1.06F;
                this.rightArm.xScale = 1.08F;
                this.leftArm.xScale = 1.08F;
            }
        }
    }
}
