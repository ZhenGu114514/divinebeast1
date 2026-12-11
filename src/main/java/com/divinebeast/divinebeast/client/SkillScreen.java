package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.SkillSpendMessage;
import com.divinebeast.divinebeast.skill.SkillTrees;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 第 13/14 批技能界面：实线 / 虚线 / 共通 三页，共 99 个技能。
 *
 * <p>优化：加宽面板、4 列网格、消耗右对齐、悬停显示家族说明、底部状态行、
 * 页签高亮与技能数提示；同一家族需按层级依次解锁。
 */
public class SkillScreen extends Screen {

    private static final int PANEL_WIDTH = 430;
    private static final int PANEL_HEIGHT = 380;
    private static final int[] TREES = {SkillTrees.REAL, SkillTrees.VOID, SkillTrees.COMMON};
    private static final String[] TAB_KEYS = {
            "skill.divinebeast.tree.real", "skill.divinebeast.tree.void",
            "skill.divinebeast.tree.common"
    };
    private static final String[] TAB_COUNTS = {"44", "44", "11"};
    private static final String[] ROMAN = {"I", "II", "III", "IV"};
    private static final int CELL_WIDTH = 97;
    private static final int CELL_HEIGHT = 22;
    private static final int COLUMNS = 4;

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
        gui.fill(x + 4, y + 4, x + PANEL_WIDTH - 4, y + PANEL_HEIGHT - 4, 0xF0161622);
        gui.drawString(this.font, this.title, x + 12, y + 9, 0xFFFFFF, false);
        gui.drawString(this.font,
                Component.translatable("skill.divinebeast.points",
                        SkillClient.points(), SkillClient.maxPoints()),
                x + PANEL_WIDTH - 12 - this.font.width(Component.translatable(
                        "skill.divinebeast.points", SkillClient.points(), SkillClient.maxPoints())),
                y + 9, 0xFFFF55, false);
        // 页签
        for (int i = 0; i < 3; i++) {
            int bx = x + 12 + i * 136;
            boolean active = this.tab == i;
            gui.fill(bx, y + 26, bx + 132, y + 44, active ? 0xFF3A5A8A : 0xFF222230);
            Component label = Component.translatable(TAB_KEYS[i]);
            gui.drawString(this.font, label, bx + 6, y + 31,
                    active ? 0xFFFFFF : 0xFFB0B0B0, false);
            gui.drawString(this.font, TAB_COUNTS[i], bx + 120, y + 31,
                    active ? 0xFFB0FFB0 : 0xFF808080, false);
        }
        int tree = TREES[this.tab];
        int count = SkillTrees.count(tree);
        int hovered = -1;
        for (int i = 0; i < count; i++) {
            int[] b = nodeBounds(x, y, i);
            var node = SkillTrees.node(tree, i);
            boolean unlocked = (SkillClient.mask(tree) & (1L << i)) != 0L;
            int previous = SkillTrees.requiredPrevious(tree, i);
            boolean hasPrevious = previous < 0
                    || (SkillClient.mask(tree) & (1L << previous)) != 0L;
            boolean affordable = SkillClient.points() >= node.cost;
            boolean hover = mouseX >= b[0] && mouseX <= b[0] + b[2]
                    && mouseY >= b[1] && mouseY <= b[1] + b[3];
            if (hover) {
                hovered = i;
            }
            int background = unlocked ? 0xFF2F5A38
                    : !hasPrevious ? 0xFF1A1A1A
                    : hover ? 0xFF4A4A2A
                    : affordable ? 0xFF3A3A24 : 0xFF2A2A36;
            gui.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], background);
            String label = Component.translatable(node.family.nameKey).getString()
                    + " " + ROMAN[Math.min(3, node.tier)];
            gui.drawString(this.font, label, b[0] + 3, b[1] + 3,
                    unlocked ? 0xFF9BE8A8 : hasPrevious ? 0xFFE0E0E0 : 0xFF707070, false);
            int costColor = unlocked ? 0xFF7BC88A : affordable && hasPrevious ? 0xFFFFD770 : 0xFF707070;
            String cost = unlocked ? "OK" : ("-" + node.cost);
            gui.drawString(this.font, cost,
                    b[0] + b[2] - 3 - this.font.width(cost), b[1] + 3, costColor, false);
        }
        // 底部说明 / 悬停说明
        Component footer;
        if (hovered >= 0) {
            var node = SkillTrees.node(tree, hovered);
            footer = Component.translatable(node.family.descKey)
                    .copy().append(" · ").append(Component.translatable("skill.divinebeast.cost", node.cost));
        } else {
            footer = Component.translatable("skill.divinebeast.hint");
        }
        gui.drawString(this.font, footer, x + 12, y + PANEL_HEIGHT - 20, 0xFFAAAAAA, false);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    private static int[] nodeBounds(int x, int y, int index) {
        int column = index % COLUMNS;
        int row = index / COLUMNS;
        return new int[]{x + 12 + column * (CELL_WIDTH + 6), y + 52 + row * CELL_HEIGHT,
                CELL_WIDTH, CELL_HEIGHT - 2};
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        for (int i = 0; i < 3; i++) {
            int bx = x + 12 + i * 136;
            if (mouseX >= bx && mouseX <= bx + 132 && mouseY >= y + 26 && mouseY <= y + 44) {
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
