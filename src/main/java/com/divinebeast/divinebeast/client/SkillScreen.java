package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.SkillSpendMessage;
import com.divinebeast.divinebeast.skill.SkillTrees;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 第 13 批技能界面：实线 / 虚线 / 共通 三页，共 99 个技能。
 * 每个技能显示家族、层级与消耗；同一家族需按层级依次解锁。
 */
public class SkillScreen extends Screen {

    private static final int PANEL_WIDTH = 400;
    private static final int PANEL_HEIGHT = 320;
    private static final int[] TREES = {SkillTrees.REAL, SkillTrees.VOID, SkillTrees.COMMON};
    private static final String[] TAB_KEYS = {
            "skill.divinebeast.tree.real", "skill.divinebeast.tree.void",
            "skill.divinebeast.tree.common"
    };
    private static final String[] ROMAN = {"I", "II", "III", "IV"};

    private int tab;

    public SkillScreen() {
        super(Component.translatable("skill.divinebeast.title"));
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui);
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        gui.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xF0101018);
        gui.drawString(this.font, this.title, x + 12, y + 8, 0xFFFFFF, false);
        gui.drawString(this.font,
                Component.translatable("skill.divinebeast.points",
                        SkillClient.points(), SkillClient.maxPoints()),
                x + 12, y + 22, 0xFFFF55, false);
        // 页签
        for (int i = 0; i < 3; i++) {
            int bx = x + 12 + i * 124;
            boolean active = this.tab == i;
            gui.fill(bx, y + 36, bx + 118, y + 52, active ? 0xFF3A5A8A : 0xFF262630);
            gui.drawString(this.font, Component.translatable(TAB_KEYS[i]),
                    bx + 6, y + 40, active ? 0xFFFFFF : 0xFFB0B0B0, false);
        }
        int tree = TREES[this.tab];
        int count = SkillTrees.count(tree);
        for (int i = 0; i < count; i++) {
            int[] b = nodeBounds(x, y, i);
            int nodeTree = tree;
            var node = SkillTrees.node(nodeTree, i);
            boolean unlocked = (SkillClient.mask(nodeTree) & (1L << i)) != 0L;
            int previous = SkillTrees.requiredPrevious(nodeTree, i);
            boolean hasPrevious = previous < 0
                    || (SkillClient.mask(nodeTree) & (1L << previous)) != 0L;
            boolean affordable = SkillClient.points() >= node.cost;
            int background = unlocked ? 0xFF2F5A38
                    : !hasPrevious ? 0xFF1A1A1A
                    : affordable ? 0xFF3A3A24 : 0xFF2A2A36;
            gui.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], background);
            String label = Component.translatable(node.family.nameKey).getString()
                    + " " + ROMAN[Math.min(3, node.tier)];
            gui.drawString(this.font, label, b[0] + 3, b[1] + 3,
                    unlocked ? 0xFF9BE8A8 : hasPrevious ? 0xFFE0E0E0 : 0xFF707070, false);
            if (!unlocked) {
                gui.drawString(this.font, Component.translatable("skill.divinebeast.cost", node.cost)
                                .getString(),
                        b[0] + 3, b[1] + 10, hasPrevious ? 0xFFFF88 : 0xFF707070, false);
            }
        }
        gui.drawString(this.font, Component.translatable("skill.divinebeast.hint"),
                x + 12, y + PANEL_HEIGHT - 16, 0xFFAAAAAA, false);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    private static int[] nodeBounds(int x, int y, int index) {
        int column = index % 4;
        int row = index / 4;
        return new int[]{x + 12 + column * 96, y + 58 + row * 22, 92, 20};
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        for (int i = 0; i < 3; i++) {
            int bx = x + 12 + i * 124;
            if (mouseX >= bx && mouseX <= bx + 118 && mouseY >= y + 36 && mouseY <= y + 52) {
                this.tab = i;
                return true;
            }
        }
        int tree = TREES[this.tab];
        int count = SkillTrees.count(tree);
        for (int i = 0; i < count; i++) {
            int[] b = nodeBounds(x, y, i);
            if (mouseX >= b[0] && mouseX <= b[0] + b[2]
                    && mouseY >= b[1] && mouseY <= b[1] + b[3]) {
                Networking.sendToServer(new SkillSpendMessage(tree, i));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
