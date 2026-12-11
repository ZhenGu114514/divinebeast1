package com.divinebeast.divinebeast.skill;

/** 技能树节点定义（实界线 / 虚界线各 8 个节点，1 点解锁 1 个节点）。 */
public final class SkillTrees {

    public static final int REAL = 0;
    public static final int VOID = 1;
    public static final int NODES = 8;

    /** 节点名称语言键：第一维 = 线（实/虚），第二维 = 节点序号 */
    public static final String[][] NAME_KEYS = {
            {
                    "skill.divinebeast.real.0", "skill.divinebeast.real.1",
                    "skill.divinebeast.real.2", "skill.divinebeast.real.3",
                    "skill.divinebeast.real.4", "skill.divinebeast.real.5",
                    "skill.divinebeast.real.6", "skill.divinebeast.real.7"
            },
            {
                    "skill.divinebeast.void.0", "skill.divinebeast.void.1",
                    "skill.divinebeast.void.2", "skill.divinebeast.void.3",
                    "skill.divinebeast.void.4", "skill.divinebeast.void.5",
                    "skill.divinebeast.void.6", "skill.divinebeast.void.7"
            }
    };

    /** 节点描述语言键 */
    public static final String[][] DESC_KEYS = {
            {
                    "skill.divinebeast.real.0.desc", "skill.divinebeast.real.1.desc",
                    "skill.divinebeast.real.2.desc", "skill.divinebeast.real.3.desc",
                    "skill.divinebeast.real.4.desc", "skill.divinebeast.real.5.desc",
                    "skill.divinebeast.real.6.desc", "skill.divinebeast.real.7.desc"
            },
            {
                    "skill.divinebeast.void.0.desc", "skill.divinebeast.void.1.desc",
                    "skill.divinebeast.void.2.desc", "skill.divinebeast.void.3.desc",
                    "skill.divinebeast.void.4.desc", "skill.divinebeast.void.5.desc",
                    "skill.divinebeast.void.6.desc", "skill.divinebeast.void.7.desc"
            }
    };

    private SkillTrees() {
    }
}
