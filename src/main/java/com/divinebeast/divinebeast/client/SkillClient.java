package com.divinebeast.divinebeast.client;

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

/**
 * 第 2 批客户端：情绪 HUD（左下角）+ K 键打开技能树界面。
 * 状态由服务端通过 {@code SkillSyncMessage} 每 10 tick 同步。
 */
public final class SkillClient {

    private static final KeyMapping OPEN_SKILLS = new KeyMapping(
            "key.divinebeast.skills", GLFW.GLFW_KEY_K, "key.categories.divinebeast");

    private static int emotion;
    private static int maxEmotion = 1000;
    private static int points;
    private static int realMask;
    private static int voidMask;
    private static int jumps;
    private static boolean unlimited;
    private static int era;

    private SkillClient() {
    }

    public static void accept(int newEmotion, int newMax, int newPoints, int newReal, int newVoid,
                              int newJumps, boolean newUnlimited, int newEra) {
        emotion = newEmotion;
        maxEmotion = Math.max(1, newMax);
        points = newPoints;
        realMask = newReal;
        voidMask = newVoid;
        jumps = newJumps;
        unlimited = newUnlimited;
        era = newEra;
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

    public static int points() {
        return points;
    }

    public static int mask(int tree) {
        return tree == 0 ? realMask : voidMask;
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
        int width = minecraft.getWindow().getGuiScaledWidth();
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
                Component.translatable("skill.divinebeast.hud_points", points),
                x, y + 10, 0xFFFF77, false);
        double ratio = emotion / (double) maxEmotion;
        String attack = String.format(java.util.Locale.ROOT, "%.1f (+%.0f%%)",
                ratio * 12.0D, ratio * 25.0D);
        String armor = String.format(java.util.Locale.ROOT, "%.1f (+%.0f%%)",
                ratio * 10.0D, ratio * 25.0D);
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_bonus", attack, armor),
                x, y + 34, 0xFFB070, false);
        gui.drawString(minecraft.font,
                Component.translatable("skill.divinebeast.hud_hint"),
                x, y + 22, 0xFFAAAAAA, false);
    }
}
