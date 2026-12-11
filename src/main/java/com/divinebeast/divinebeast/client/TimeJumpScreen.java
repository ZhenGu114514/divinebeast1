package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.TimeJumpMessage;
import com.divinebeast.divinebeast.world.TimeMachineSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 时间跳跃界面：显示本轮回剩余跳跃次数，点击开始跳跃。 */
public class TimeJumpScreen extends Screen {

    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_HEIGHT = 120;

    public TimeJumpScreen() {
        super(Component.translatable("divinebeast.time.title"));
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui);
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        gui.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xE8101020);
        gui.drawString(this.font, this.title, x + 12, y + 10, 0xFFFFFF, false);
        gui.drawString(this.font,
                Component.translatable(SkillClient.unlimited()
                                ? "divinebeast.time.remaining_unlimited"
                                : "divinebeast.time.remaining",
                        TimeMachineSystem.MAX_JUMPS - SkillClient.jumps(),
                        TimeMachineSystem.MAX_JUMPS),
                x + 12, y + 28, 0xFFD770, false);
        int buttonY = y + 76;
        boolean canJump = SkillClient.unlimited() || SkillClient.jumps() < TimeMachineSystem.MAX_JUMPS;
        gui.fill(x + 12, buttonY, x + PANEL_WIDTH - 12, buttonY + 20,
                canJump ? 0xFF3A5A8A : 0xFF333333);
        gui.drawString(this.font,
                Component.translatable(canJump ? "divinebeast.time.jump_button"
                        : "divinebeast.time.exhausted"),
                x + 20, buttonY + 6, canJump ? 0xFFFFFF : 0x888888, false);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        int buttonY = y + 76;
        if ((SkillClient.unlimited() || SkillClient.jumps() < TimeMachineSystem.MAX_JUMPS)
                && mouseX >= x + 12 && mouseX <= x + PANEL_WIDTH - 12
                && mouseY >= buttonY && mouseY <= buttonY + 20) {
            Networking.sendToServer(new TimeJumpMessage());
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
