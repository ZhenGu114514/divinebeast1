package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.boss.DivineBoss;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/**
 * 客户端表现层（只在客户端加载）：
 *
 * <ul>
 *   <li><b>罗盘 HUD</b>：手持（主手或副手）任一罗盘时，在屏幕中央偏下、血条 / 经验条上方
 *       显示该 boss 场地的坐标与距离（数据由 {@link ClientArenaInfo} 缓存）；</li>
 *   <li><b>光柱震动</b>：收到 {@code ShakeScreenMessage} 后让摄像机偏转抖动；</li>
 *   <li><b>全屏大字</b>：收到 {@code BigTitleMessage} 后用白色粗体把『我』/『兽』/『祂』
 *       铺满大半个屏幕，并做淡入淡出。</li>
 * </ul>
 */
public final class CinematicClient {

    /** 大字显示时长由服务端指定，这里只做淡入/淡出。 */
    private static int shakeTicks;
    private static int titleTicks;
    private static int titleTotal = 1;
    private static int titleKind = -1;

    private CinematicClient() {
    }

    /** 由 {@code BossClient.init} 在客户端初始化时调用。 */
    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(CinematicClient::onRenderGui);
        MinecraftForge.EVENT_BUS.addListener(CinematicClient::onCameraAngles);
        MinecraftForge.EVENT_BUS.addListener(CinematicClient::onClientTick);
    }

    public static void shake(int ticks) {
        shakeTicks = Math.max(shakeTicks, ticks);
    }

    public static void showTitle(int kind, int ticks) {
        titleKind = kind;
        titleTicks = ticks;
        titleTotal = Math.max(1, ticks);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (shakeTicks > 0) {
            shakeTicks--;
        }
        if (titleTicks > 0) {
            titleTicks--;
        }
        if (Minecraft.getInstance().level == null) {
            // 退出世界：清掉缓存与演出状态
            ClientArenaInfo.clear();
            shakeTicks = 0;
            titleTicks = 0;
            titleKind = -1;
        }
    }

    // ==================================================================
    // 光柱：画面抖动
    // ==================================================================

    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTicks <= 0) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        double phase = (minecraft.player.tickCount + event.getPartialTick()) * 1.9D;
        float fade = Math.min(1.0F, shakeTicks / 20.0F);
        event.setYaw((float) (event.getYaw() + Math.sin(phase) * 1.1D * fade));
        event.setPitch((float) (event.getPitch() + Math.cos(phase * 1.3D) * 0.9D * fade));
        event.setRoll((float) (event.getRoll() + Math.sin(phase * 0.7D) * 2.2D * fade));
    }

    // ==================================================================
    // HUD
    // ==================================================================

    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        renderCompass(graphics, minecraft, width, height);
        renderTitle(graphics, minecraft, width, height);
    }

    /**
     * 罗盘 HUD：屏幕中央偏下、血条与经验条上方两行文字。
     * 第一行 = 『我』 (x, z)，第二行 = 距离 / 维度提示。
     */
    private static void renderCompass(GuiGraphics graphics, Minecraft minecraft, int width, int height) {
        DivineBoss.Kind kind = compassKind(minecraft.player.getMainHandItem());
        if (kind == null) {
            kind = compassKind(minecraft.player.getOffhandItem());
        }
        if (kind == null) {
            return;
        }
        ClientArenaInfo.Site site = ClientArenaInfo.site(kind.ordinal());
        if (site == null || !site.chosen()) {
            return;
        }
        String currentDimension = minecraft.level.dimension().location().toString();
        boolean sameDimension = currentDimension.equals(site.dimension());

        Component first = Component.literal("『" + kindName(kind) + "』  ("
                + site.x() + ", " + site.z() + ")");
        Component second;
        if (sameDimension) {
            double dx = site.x() + 0.5D - minecraft.player.getX();
            double dz = site.z() + 0.5D - minecraft.player.getZ();
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            second = Component.literal("距离 " + distance + " 格");
        } else {
            second = Component.literal("（在另一个维度）");
        }
        int y = height - 55;   // 血条（height-39）与经验条（height-29）之上
        graphics.drawCenteredString(minecraft.font, first, width / 2, y, 0xFFFFFFFF);
        graphics.drawCenteredString(minecraft.font, second, width / 2, y + 11, 0xFFBBBBBB);
    }

    /** 全屏大字：白色粗体，缩放到大约占满大半个屏幕，并做淡入淡出。 */
    private static void renderTitle(GuiGraphics graphics, Minecraft minecraft, int width, int height) {
        if (titleTicks <= 0 || titleKind < 0) {
            return;
        }
        DivineBoss.Kind[] kinds = DivineBoss.Kind.values();
        DivineBoss.Kind kind = kinds[Math.min(titleKind, kinds.length - 1)];
        Component text = Component.literal("『" + kindName(kind) + "』").withStyle(ChatFormatting.BOLD);

        float fadeIn = Math.min(1.0F, (titleTotal - titleTicks) / 10.0F);
        float fadeOut = Math.min(1.0F, titleTicks / 20.0F);
        float alpha = Math.max(0.0F, Math.min(fadeIn, fadeOut));
        int color = ((int) (alpha * 255.0F) << 24) | 0xFFFFFF;

        int textWidth = minecraft.font.width(text);
        float scaleX = width * 0.9F / Math.max(1, textWidth);
        float scaleY = height * 0.45F / 9.0F;
        float scale = Math.min(scaleX, scaleY);

        graphics.pose().pushPose();
        graphics.pose().translate(width / 2.0F, height / 2.0F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(minecraft.font, text, -textWidth / 2, -4, color, true);
        graphics.pose().popPose();
    }

    // ==================================================================
    // 工具
    // ==================================================================

    /** 手上的物品如果是某个 boss 的罗盘，返回对应 boss，否则 null。 */
    private static DivineBoss.Kind compassKind(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(com.divinebeast.divinebeast.item.ModItems.SELF_COMPASS.get())) {
            return DivineBoss.Kind.SELF;
        }
        if (stack.is(com.divinebeast.divinebeast.item.ModItems.BEAST_COMPASS.get())) {
            return DivineBoss.Kind.BEAST;
        }
        if (stack.is(com.divinebeast.divinebeast.item.ModItems.HE_COMPASS.get())) {
            return DivineBoss.Kind.HE;
        }
        return null;
    }

    /** boss 名称（走语言文件：我 / 兽 / 祂）。 */
    private static String kindName(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> Component.translatable("entity.divinebeast.self_boss").getString();
            case BEAST -> Component.translatable("entity.divinebeast.beast_boss").getString();
            case HE -> Component.translatable("entity.divinebeast.he_boss").getString();
        };
    }
}
