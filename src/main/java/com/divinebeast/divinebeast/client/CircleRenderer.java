package com.divinebeast.divinebeast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import org.joml.Matrix4f;

/**
 * 客户端法阵渲染：直接在世界里用法阵专用的发光线条绘制圆 / 多边形 / 径向辐条。
 *
 * <p>与粒子方案相比：服务端只在法阵开始/结束时各发一条 {@code CircleRenderMessage}，
 * 之后每帧都在客户端本地绘制 —— 线条可以随时加密到任意精度（0.01 格间距也不花网络包），
 * 彻底避免"几万粒子包卡服"的问题。
 */
public final class CircleRenderer {

    /** 法阵形状：{半径比例, 边数}，边数 0 = 圆，负数 = 径向辐条（根数 = -边数） */
    private static final double[][] RINGS_SELF = {
            {1.00D, 0}, {0.97D, 0}, {0.90D, 12}, {0.82D, 6}, {0.74D, 4}, {0.66D, -16},
            {0.58D, 8}, {0.50D, 3}, {0.42D, 10}, {0.34D, 0}, {0.26D, 16}, {0.18D, 6}
    };
    private static final double[][] RINGS_BEAST = {
            {1.00D, 0}, {0.95D, 0}, {0.88D, 3}, {0.78D, -12}, {0.68D, 6}, {0.58D, 5},
            {0.48D, 8}, {0.38D, 0}, {0.28D, 9}, {0.18D, 0}
    };
    private static final double[][] RINGS_HE = {
            {1.00D, 0}, {0.96D, 16}, {0.90D, 0}, {0.84D, 12}, {0.76D, 8}, {0.68D, -20},
            {0.60D, 5}, {0.52D, 10}, {0.44D, 6}, {0.36D, 9}, {0.28D, 0}, {0.18D, 4}
    };

    /** 三种 boss 的主色 / 副色（打包 RGB） */
    private static final int[] MAIN_COLOR = {0xFFFFFF, 0xFF5522, 0xCC88FF};
    private static final int[] ACCENT_COLOR = {0xFFDD66, 0xFFAA00, 0x88FFFF};

    /** 法阵半径（与服务端 BossArena.RADIUS 一致） */
    private static final double ARENA_RADIUS = 100.0D;

    private static volatile boolean active;
    private static volatile int kind;
    private static volatile double centerX;
    private static volatile double centerY;
    private static volatile double centerZ;
    private static float fade = 0.0F;   // 初始为 0：法阵没激活时什么都不画

    private CircleRenderer() {
    }

    /** 收到服务端消息：开始 / 结束法阵。 */
    public static void accept(int newKind, int siteX, int siteZ, double circleY, boolean activeNow) {
        kind = Math.max(0, Math.min(2, newKind));
        centerX = siteX + 0.5D;
        centerZ = siteZ + 0.5D;
        centerY = circleY;
        if (activeNow) {
            fade = 1.0F;
        }
        active = activeNow;
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(CircleRenderer::onRenderLevel);
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (!active && fade <= 0.01F) {
            return;
        }
        try {
            renderCircle(event);
        } catch (Throwable t) {
            // 客户端渲染绝不能把游戏搞崩：出异常就关掉法阵
            active = false;
            fade = 0.0F;
        }
    }

    private static void renderCircle(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        if (!active) {
            fade -= 0.025F;   // 结束时淡出
        }
        // 1.20.1 的 RenderLevelStageEvent 没有 getMultiBufferSource()，
        // 必须从 Minecraft#renderBuffers() 自己取 BufferSource 再按 RenderType 批量提交
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(centerX - camera.x, centerY - camera.y, centerZ - camera.z);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer buffer = buffers.getBuffer(RenderType.lines());
        float alpha = Math.max(0.0F, Math.min(1.0F, fade));
        double[][] rings = ringsFor(kind);
        int main = MAIN_COLOR[kind];
        int accent = ACCENT_COLOR[kind];
        for (int i = 0; i < rings.length; i++) {
            double radius = ARENA_RADIUS * rings[i][0];
            int sides = (int) rings[i][1];
            int color = (i % 2 == 0) ? main : accent;
            // 三层叠加模拟线宽与辉光
            drawShape(buffer, matrix, radius, sides, color, alpha * 0.55F);
            drawShape(buffer, matrix, radius * 0.998D, sides, color, alpha);
            drawShape(buffer, matrix, radius * 1.002D, sides, color, alpha * 0.55F);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static double[][] ringsFor(int kindIndex) {
        return switch (kindIndex) {
            case 1 -> RINGS_BEAST;
            case 2 -> RINGS_HE;
            default -> RINGS_SELF;
        };
    }

    /** 画一个圆 / 多边形 / 辐条（本地坐标，原点已在法阵中心）。 */
    private static void drawShape(VertexConsumer buffer, Matrix4f matrix, double radius, int sides,
                                  int color, float alpha) {
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        if (sides < 0) {
            int count = -sides;
            for (int i = 0; i < count; i++) {
                double angle = i * Math.PI * 2.0D / count;
                line(buffer, matrix,
                        Math.cos(angle) * radius * 0.18D, 0.0D, Math.sin(angle) * radius * 0.18D,
                        Math.cos(angle) * radius, 0.0D, Math.sin(angle) * radius,
                        r, g, b, alpha);
            }
            return;
        }
        int segments = sides <= 2 ? 96 : sides;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0D / segments;
            double a1 = (i + 1) * Math.PI * 2.0D / segments;
            line(buffer, matrix,
                    Math.cos(a0) * radius, 0.0D, Math.sin(a0) * radius,
                    Math.cos(a1) * radius, 0.0D, Math.sin(a1) * radius,
                    r, g, b, alpha);
        }
    }

    private static void line(VertexConsumer buffer, Matrix4f matrix,
                             double x0, double y0, double z0,
                             double x1, double y1, double z1,
                             float r, float g, float b, float alpha) {
        // RenderType.lines() 的顶点格式是 POSITION_COLOR_NORMAL，缺 normal 会抛
        // "Not filled all elements of the vertex" 并导致客户端崩溃！
        double dx = x1 - x0;
        double dz = z1 - z0;
        double len = Math.sqrt(dx * dx + dz * dz);
        float nx = 0.0F;
        float ny = 1.0F;
        float nz = 0.0F;
        if (len > 1.0E-6D) {
            nx = (float) (-dz / len);
            ny = 0.0F;
            nz = (float) (dx / len);
        }
        buffer.vertex(matrix, (float) x0, (float) y0, (float) z0)
                .color(r, g, b, alpha).normal(nx, ny, nz).endVertex();
        buffer.vertex(matrix, (float) x1, (float) y1, (float) z1)
                .color(r, g, b, alpha).normal(nx, ny, nz).endVertex();
    }
}
