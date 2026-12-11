package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.SkillSpendMessage;
import com.divinebeast.divinebeast.skill.SkillTrees;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 技能树界面：左列实界、右列虚界，点击节点消耗 1 技能点解锁。 */
public class SkillScreen extends Screen {

    private static final int PANEL_WIDTH = 330;
    private static final int PANEL_HEIGHT = 230;

    public SkillScreen() {
        super(Component.translatable("skill.divinebeast.title"));
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui);
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        gui.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xE8101018);
        gui.drawString(this.font, this.title, x + 12, y + 8, 0xFFFFFF, false);
        gui.drawString(this.font,
                Component.translatable("skill.divinebeast.points", SkillClient.points()),
                x + 12, y + 22, 0xFFFF55, false);
        gui.drawString(this.font, Component.translatable("skill.divinebeast.tree.real"),
                x + 12, y + 34, 0xFF9BE8A8, false);
        gui.drawString(this.font, Component.translatable("skill.divinebeast.tree.void"),
                x + 175, y + 34, 0xFFC8A8FF, false);
        for (int tree = 0; tree < 2; tree++) {
            for (int node = 0; node < SkillTrees.NODES; node++) {
                int[] b = bounds(x, y, tree, node);
                boolean unlocked = (SkillClient.mask(tree) & (1 << node)) != 0;
                gui.fill(b[0], b[1], b[0] + b[2], b[1] + b[3],
                        unlocked ? 0xFF2F5A38 : 0xFF2A2A36);
                gui.drawString(this.font,
                        Component.translatable(SkillTrees.NAME_KEYS[tree][node]),
                        b[0] + 4, b[1] + 4, unlocked ? 0xFF9BE8A8 : 0xFFE0E0E0, false);
            }
        }
        gui.drawString(this.font, Component.translatable("skill.divinebeast.hint"),
                x + 12, y + PANEL_HEIGHT - 16, 0xFFAAAAAA, false);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    private static int[] bounds(int x, int y, int tree, int node) {
        int column = tree == 0 ? 0 : 1;
        return new int[]{x + 12 + column * 163, y + 46 + node * 21, 150, 17};
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        for (int tree = 0; tree < 2; tree++) {
            for (int node = 0; node < SkillTrees.NODES; node++) {
                int[] b = bounds(x, y, tree, node);
                if (mouseX >= b[0] && mouseX <= b[0] + b[2]
                        && mouseY >= b[1] && mouseY <= b[1] + b[3]) {
                    Networking.sendToServer(new SkillSpendMessage(tree, node));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
