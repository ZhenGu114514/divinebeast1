package com.divinebeast.divinebeast.skill;

/**
 * 第 13 批：99 技能数据表（实线 44 + 虚线 44 + 共通 11）。
 *
 * <p>每个技能树 = 11 个效果家族 × 4 个层级（共 44），共通树 = 11 个单层技能。
 * 技能点消耗随层级（技能效果强弱 / 前置顺序）递增：层级 1/2/3/4 分别消耗 1/3/5/7 点，
 * 共通技能每个 6 点。同一家族必须按层级依次解锁。
 */
public final class SkillTrees {

    public static final int REAL = 0;
    public static final int VOID = 1;
    public static final int COMMON = 2;

    public static final int REAL_NODES = 44;
    public static final int VOID_NODES = 44;
    public static final int COMMON_NODES = 11;
    public static final int TOTAL_NODES = REAL_NODES + VOID_NODES + COMMON_NODES; // 99
    /** 技能点上限：足够点满全部 99 个技能（总消耗 418） */
    public static final int MAX_POINTS = 500;

    private static final int[] TIER_COSTS = {1, 3, 5, 7};
    private static final int COMMON_COST = 6;

    /** 效果家族 */
    public enum Family {
        MAX_HEALTH("max_health", 3.0D, 0.04D),
        ARMOR("armor", 2.0D, 0.05D),
        ATTACK("attack", 2.0D, 0.05D),
        SPEED("speed", 0.0D, 0.02D),
        LUCK("luck", 1.0D, 0.0D),
        KNOCKBACK("knockback", 0.08D, 0.0D),
        DODGE("dodge", 0.02D, 0.0D),
        REGEN("regen", 0.5D, 0.0D),
        HEAL_ON_HURT("heal_on_hurt", 1.0D, 0.0D),
        DAMAGE_REDUCTION("damage_reduction", 0.0D, 0.02D),
        THORNS("thorns", 1.0D, 0.0D),
        CRIT("crit", 0.0D, 0.03D),
        LIFESTEAL("lifesteal", 0.0D, 0.03D),
        EMOTION_GAIN("emotion_gain", 0.0D, 0.05D),
        EMOTION_ATTACK("emotion_attack", 0.0D, 0.02D),
        JUMP("jump", 1.0D, 0.0D),
        ABSORPTION("absorption", 1.0D, 0.0D),
        REVIVE("revive", 0.0D, 0.0D);

        public final String nameKey;
        public final String descKey;
        public final double flatPerTier;
        public final double percentPerTier;

        Family(String id, double flatPerTier, double percentPerTier) {
            this.nameKey = "skill.family." + id + ".name";
            this.descKey = "skill.family." + id + ".desc";
            this.flatPerTier = flatPerTier;
            this.percentPerTier = percentPerTier;
        }
    }

    /** 单个技能节点 */
    public static final class Node {
        public final int tree;
        public final int index;
        public final Family family;
        public final int tier;
        public final int cost;

        private Node(int tree, int index, Family family, int tier, int cost) {
            this.tree = tree;
            this.index = index;
            this.family = family;
            this.tier = tier;
            this.cost = cost;
        }

        public double flat() {
            return this.family.flatPerTier * (this.tier + 1);
        }

        public double percent() {
            return this.family.percentPerTier * (this.tier + 1);
        }
    }

    private static final Family[] REAL_FAMILIES = {
            Family.MAX_HEALTH, Family.ARMOR, Family.DAMAGE_REDUCTION, Family.DODGE,
            Family.REGEN, Family.HEAL_ON_HURT, Family.KNOCKBACK, Family.THORNS,
            Family.SPEED, Family.LUCK, Family.ABSORPTION
    };
    private static final Family[] VOID_FAMILIES = {
            Family.ATTACK, Family.CRIT, Family.LIFESTEAL, Family.EMOTION_GAIN,
            Family.EMOTION_ATTACK, Family.SPEED, Family.MAX_HEALTH, Family.DODGE,
            Family.ARMOR, Family.LUCK, Family.JUMP
    };
    private static final Family[] COMMON_FAMILIES = {
            Family.MAX_HEALTH, Family.ARMOR, Family.ATTACK, Family.SPEED, Family.LUCK,
            Family.DODGE, Family.LIFESTEAL, Family.REGEN, Family.HEAL_ON_HURT,
            Family.DAMAGE_REDUCTION, Family.REVIVE
    };

    private static final Node[][] NODES = build();

    private SkillTrees() {
    }

    private static Node[][] build() {
        Node[][] trees = new Node[3][];
        trees[REAL] = buildTree(REAL, REAL_FAMILIES);
        trees[VOID] = buildTree(VOID, VOID_FAMILIES);
        Node[] common = new Node[COMMON_NODES];
        for (int i = 0; i < COMMON_NODES; i++) {
            common[i] = new Node(COMMON, i, COMMON_FAMILIES[i], 0, COMMON_COST);
        }
        trees[COMMON] = common;
        return trees;
    }

    private static Node[] buildTree(int tree, Family[] families) {
        Node[] nodes = new Node[44];
        for (int f = 0; f < families.length; f++) {
            for (int tier = 0; tier < 4; tier++) {
                int index = f * 4 + tier;
                nodes[index] = new Node(tree, index, families[f], tier, TIER_COSTS[tier]);
            }
        }
        return nodes;
    }

    public static Node node(int tree, int index) {
        return NODES[tree][index];
    }

    public static int count(int tree) {
        return NODES[tree].length;
    }

    /** 家族前置：同家族前一层级必须已解锁。 */
    public static int requiredPrevious(int tree, int index) {
        if (tree == COMMON) {
            return -1;
        }
        Node node = node(tree, index);
        return node.tier == 0 ? -1 : index - 1;
    }

    /** 某玩家已解锁家族的总固定值 / 总百分比（三棵树汇总）。 */
    public static double totalFlat(long[] masks, Family family) {
        double sum = 0.0D;
        for (int tree = 0; tree < 3; tree++) {
            Node[] nodes = NODES[tree];
            for (int i = 0; i < nodes.length; i++) {
                Node node = nodes[i];
                if (node.family == family && (masks[tree] & (1L << i)) != 0L) {
                    sum += node.flat();
                }
            }
        }
        return sum;
    }

    public static double totalPercent(long[] masks, Family family) {
        double sum = 0.0D;
        for (int tree = 0; tree < 3; tree++) {
            Node[] nodes = NODES[tree];
            for (int i = 0; i < nodes.length; i++) {
                Node node = nodes[i];
                if (node.family == family && (masks[tree] & (1L << i)) != 0L) {
                    sum += node.percent();
                }
            }
        }
        return sum;
    }
}
