package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.skill.SkillTrees;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.lwjgl.glfw.GLFW;

/** 第 13 批客户端：情绪/技能 HUD + K 键打开 99 技能界面。 */
public final class SkillClient {

    private static final KeyMapping OPEN_SKILLS = new KeyMapping(
            "key.divinebeast.skills", GLFW.GLFW_KEY_K, "key.categories.divinebeast");

    private static int emotion;
    private static int maxEmotion = 1000;
    private static int points;
    private static int maxPoints = SkillTrees.MAX_POINTS;
    private static long realMask;
    private static long voidMask;
    private static long commonMask;
    private static int jumps;
    private static boolean unlimited;
    private static int era;

    /** 情绪变动浮动提示（每次增减一条，2.5 秒淡出）。 */
    private record EmotionPopup(float delta, long expireAt) {
    }

    private static final java.util.List<EmotionPopup> EMOTION_POPUPS = new java.util.ArrayList<>();

    /** 服务端每发生一次情绪增减都会调用这里（见 EmotionChangeMessage）。 */
    public static void onEmotionChange(float delta) {
        if (delta == 0.0F) {
            return;
        }
        EMOTION_POPUPS.add(new EmotionPopup(delta, System.currentTimeMillis() + 2500L));
        while (EMOTION_POPUPS.size() > 6) {
            EMOTION_POPUPS.remove(0);
        }
    }

    private SkillClient() {
    }

    public static void accept(int newEmotion, int newMaxEmotion, int newPoints, int newMaxPoints,
                              long newReal, long newVoid, long newCommon,
                              int newJumps, boolean newUnlimited, int newEra) {
        emotion = newEmotion;
        maxEmotion = Math.max(1, newMaxEmotion);
        points = newPoints;
        maxPoints = Math.max(1, newMaxPoints);
        realMask = newReal;
        voidMask = newVoid;
        commonMask = newCommon;
        jumps = newJumps;
        unlimited = newUnlimited;
        era = newEra;
    }

    public static int points() {
        return points;
    }

    public static int maxPoints() {
        return maxPoints;
    }

    public static int jumps() {
        return jumps;
    }

    public static boolean unlimited() {
        return unlimited;
    }

    public static int era() {
        return era;
    }

    public static long mask(int tree) {
        return switch (tree) {
            case SkillTrees.VOID -> voidMask;
            case SkillTrees.COMMON -> commonMask;
            default -> realMask;
        };
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(SkillClient::onRegisterKeys);
        MinecraftForge.EVENT_BUS.addListener(SkillClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(SkillClient::onRenderGui);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_SKILLS);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        while (OPEN_SKILLS.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null) {
                minecraft.setScreen(new SkillScreen());
            }
        }
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        GuiGraphics gui = event.getGuiGraphics();
        int height = minecraft.getWindow().getGuiScaledHeight();
        int x = 10;
        int y = height - 46;
        gui.fill(x - 2, y - 2, x + 122, y + 8, 0x90000000);
        gui.fill(x, y, x + 120, y + 6, 0xFF3A1030);
        int fill = Math.min(120, emotion * 120 / maxEmotion);
        gui.fill(x, y, x + fill, y + 6, 0xFFE0379B);
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_emotion", emotion, maxEmotion),
                x, y - 12, 0xFFFFFF, false);
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_era",
                        Component.translatable("divinebeast.era." + era)),
                x, y - 24, 0xFFD770, false);
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_points", points, maxPoints),
                x, y + 10, 0xFFFF77, false);
        double ratio = emotion / (double) maxEmotion;
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_bonus",
                        String.format(java.util.Locale.ROOT, "%.1f (+%.0f%%)",
                                ratio * 12.0D, ratio * 25.0D),
                        String.format(java.util.Locale.ROOT, "%.1f (+%.0f%%)",
                                ratio * 10.0D, ratio * 25.0D)),
                x, y + 22, 0xFFB070, false);
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_hint"),
                x, y + 34, 0xFFAAAAAA, false);
        // 情绪每次增减的浮动提示：HUD 上方逐条显示，2.5 秒淡出
        long now = System.currentTimeMillis();
        EMOTION_POPUPS.removeIf(popup -> now >= popup.expireAt());
        int popupY = y - 38;
        for (int i = EMOTION_POPUPS.size() - 1; i >= 0; i--) {
            EmotionPopup popup = EMOTION_POPUPS.get(i);
            float remain = (popup.expireAt() - now) / 2500.0F;
            int alpha = (int) (Math.min(1.0F, remain * 3.0F) * 255.0F);
            String amount = String.format(java.util.Locale.ROOT, "%.1f", Math.abs(popup.delta()));
            Component line = popup.delta() > 0.0F
                    ? Component.translatable("skill.divinebeast.emotion_gain", amount)
                    : Component.translatable("skill.divinebeast.emotion_loss", amount);
            gui.drawString(minecraft.font, line, x, popupY,
                    (alpha << 24) | (popup.delta() > 0.0F ? 0xE0379B : 0xBBBBBB), false);
            popupY -= 11;
        }
    }
}
