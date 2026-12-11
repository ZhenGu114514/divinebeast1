package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.SkillSpendMessage;
import com.divinebeast.divinebeast.skill.SkillTrees;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 技能界面（第 16 批重制）：
 * <ul>
 *   <li>面板缩小到 300×215，适配小窗口/GUI scale；</li>
 *   <li>三个页签贴在界面<b>最左侧</b>竖排；</li>
 *   <li><b>同名效果合并为一行</b>：同一效果家族的 I~IV 级显示为一行，
 *       显示当前等级与下一级消耗，点击升下一级。</li>
 * </ul>
 */
public class SkillScreen extends Screen {

    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 215;
    private static final int[] TREES = {SkillTrees.REAL, SkillTrees.VOID, SkillTrees.COMMON};
    private static final String[] TAB_KEYS = {
            "skill.divinebeast.tab.real", "skill.divinebeast.tab.void",
            "skill.divinebeast.tab.common"
    };
    private static final String[] ROMAN = {"I", "II", "III", "IV"};

    private int tab;

    public SkillScreen() {
        super(Component.translatable("skill.divinebeast.title"));
    }

    /** 当前页按效果家族聚合后的行：家族 → 该家族的节点下标（按层级顺序）。 */
    private static Map<SkillTrees.Family, List<Integer>> rowsFor(int tree) {
        Map<SkillTrees.Family, List<Integer>> rows = new LinkedHashMap<>();
        int count = SkillTrees.count(tree);
        for (int i = 0; i < count; i++) {
            SkillTrees.Node node = SkillTrees.node(tree, i);
            rows.computeIfAbsent(node.family, key -> new ArrayList<>()).add(i);
        }
        return rows;
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui);
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        gui.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xF0101018);
        gui.fill(x + 3, y + 3, x + PANEL_WIDTH - 3, y + PANEL_HEIGHT - 3, 0xF0161622);
        gui.drawString(this.font, this.title, x + 32, y + 6, 0xFFFFFF, false);
        gui.drawString(this.font,
                Component.translatable("skill.divinebeast.points",
                        SkillClient.points(), SkillClient.maxPoints()),
                x + 32, y + 18, 0xFFFF55, false);
        // 页签：贴在最左侧竖排
        for (int i = 0; i < 3; i++) {
            int bx = x + 4;
            int by = y + 32 + i * 30;
            boolean active = this.tab == i;
            gui.fill(bx, by, bx + 24, by + 26, active ? 0xFF3A5A8A : 0xFF222230);
            Component label = Component.translatable(TAB_KEYS[i]);
            gui.drawString(this.font, label, bx + 12 - this.font.width(label) / 2, by + 9,
                    active ? 0xFFFFFF : 0xFFB0B0B0, false);
        }
        int tree = TREES[this.tab];
        Map<SkillTrees.Family, List<Integer>> rows = rowsFor(tree);
        int rowY = y + 32;
        Component hoverText = null;
        for (Map.Entry<SkillTrees.Family, List<Integer>> entry : rows.entrySet()) {
            SkillTrees.Family family = entry.getKey();
            List<Integer> indices = entry.getValue();
            int unlocked = 0;
            for (int index : indices) {
                if ((SkillClient.mask(tree) & (1L << index)) != 0L) {
                    unlocked++;
                }
            }
            boolean maxed = unlocked >= indices.size();
            SkillTrees.Node next = maxed ? SkillTrees.node(tree, indices.get(indices.size() - 1))
                    : SkillTrees.node(tree, indices.get(unlocked));
            int cost = maxed ? 0 : next.cost;
            boolean affordable = SkillClient.points() >= cost;
            boolean hover = mouseX >= x + 32 && mouseX <= x + PANEL_WIDTH - 6
                    && mouseY >= rowY && mouseY <= rowY + 14;
            int background = maxed ? 0xFF2F5A38 : hover ? 0xFF3A3A2A
                    : affordable ? 0xFF33331E : 0xFF2A2A36;
            gui.fill(x + 32, rowY, x + PANEL_WIDTH - 6, rowY + 14, background);
            String name = Component.translatable(family.nameKey).getString();
            gui.drawString(this.font, name, x + 36, rowY + 3,
                    maxed ? 0xFF9BE8A8 : 0xFFE0E0E0, false);
            // 等级小格：已解锁亮起，最多 4 格
            int pips = indices.size();
            for (int p = 0; p < pips; p++) {
                int pipX = x + 150 + p * 5;
                gui.fill(pipX, rowY + 5, pipX + 4, rowY + 9,
                        p < unlocked ? 0xFF9BE8A8 : 0xFF444450);
            }
            String costText = maxed ? "MAX" : ("-" + cost);
            gui.drawString(this.font, costText,
                    x + PANEL_WIDTH - 8 - this.font.width(costText), rowY + 3,
                    maxed ? 0xFF7BC88A : affordable ? 0xFFFFD770 : 0xFF707070, false);
            if (hover) {
                hoverText = maxed
                        ? Component.translatable(family.descKey)
                        : Component.translatable(family.descKey).copy()
                                .append(" · ").append(Component.translatable(
                                        "skill.divinebeast.cost", cost));
            }
            rowY += 15;
        }
        Component footer = hoverText != null ? hoverText
                : Component.translatable("skill.divinebeast.hint");
        gui.drawString(this.font, footer, x + 8, y + PANEL_HEIGHT - 12, 0xFFAAAAAA, false);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        for (int i = 0; i < 3; i++) {
            int bx = x + 4;
            int by = y + 32 + i * 30;
            if (mouseX >= bx && mouseX <= bx + 24 && mouseY >= by && mouseY <= by + 26) {
                this.tab = i;
                return true;
            }
        }
        int tree = TREES[this.tab];
        Map<SkillTrees.Family, List<Integer>> rows = rowsFor(tree);
        int rowY = y + 32;
        for (Map.Entry<SkillTrees.Family, List<Integer>> entry : rows.entrySet()) {
            if (mouseX >= x + 32 && mouseX <= x + PANEL_WIDTH - 6
                    && mouseY >= rowY && mouseY <= rowY + 14) {
                List<Integer> indices = entry.getValue();
                int unlocked = 0;
                for (int index : indices) {
                    if ((SkillClient.mask(tree) & (1L << index)) != 0L) {
                        unlocked++;
                    }
                }
                if (unlocked < indices.size()) {
                    Networking.sendToServer(new SkillSpendMessage(tree, indices.get(unlocked)));
                }
                return true;
            }
            rowY += 15;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
