package com.divinebeast.divinebeast;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * 模组配置（COMMON）。
 *
 * <p>注册后在「模组列表 → Divine &amp; Beast 祂 → 配置」里会直接出现这些开关，不需要占用键位。
 *
 * <p><b>1.7.20 起：以下四项全部默认关闭</b>，需要在配置菜单里手动打开才生效
 * （伤害类"特殊伤害"与两个磁吸类效果都属于会大幅改变游戏体验的东西，默认不干预）：
 *
 * <ul>
 *   <li><b>htrue_true_damage</b> —— 真者祂攻击时附加的「天罚」等值真伤与「归墟」等值虚空伤害；</li>
 *   <li><b>htrue_execution</b> —— 真者祂「神威·诛灭」（多段 / 范围 / 逻辑致死 / 兜底抹除）；</li>
 *   <li><b>htrue_magnet_items</b> —— 「15 磁界」：每 10 tick 把 16 格内的掉落物与经验球拉到脚下；</li>
 *   <li><b>htrue_magnet_loot</b> —— 「97 万有」：击杀掉落物品数量 ×10、挖掘掉落经验 ×10。</li>
 * </ul>
 *
 * <p>⚠ <b>已有存档的注意</b>：Forge 的配置默认值只在生成 <b>新</b> 的
 * {@code config/divinebeast-common.toml} 时生效。如果以前生成过该文件，里面已经写着
 * {@code htrue_true_damage = true} / {@code htrue_execution = true}，需要手动改成 {@code false}
 * （或直接删掉该文件让默认值重新生成）。
 *
 * <p>注意：『祂』救赎的两项效果（生物不主动把你选为目标 / 攻击未带印记生物改为回满血）
 * <b>不进配置</b>，它们合并在同一个游戏内按键上（默认未绑定，见 {@code ClientKeybinds}
 * 的「救赎形态 开关」）；「10 光之领域」的范围伤害同样仍由游戏内按键控制。
 *
 * <p>用 COMMON 而非 SERVER 类型，是为了让它出现在模组列表里（SERVER 类型只在存档内配置）。
 * 判定发生在服务端，因此配置以服务端（单人游戏即本机）的值为准。
 */
public final class DivineBeastConfig {

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** 真者祂：攻击附加的等值真伤（天罚）与等值虚空伤害（归墟）—— 默认关闭 */
    public static final ForgeConfigSpec.BooleanValue HTRUE_TRUE_DAMAGE = BUILDER
            .comment("真者祂：攻击时附加「天罚」等值真伤 + 「归墟」等值虚空伤害 (default: false)",
                    "True One: extra equal true damage + equal void damage on every attack")
            .define("htrue_true_damage", false);

    /** 真者祂：神威·诛灭（多段 / 范围 / 逻辑致死 / 兜底抹除）—— 默认关闭 */
    public static final ForgeConfigSpec.BooleanValue HTRUE_EXECUTION = BUILDER
            .comment("真者祂：神威·诛灭 —— 命中时依次施展 多段 / 范围 / 逻辑致死 / 兜底抹除 (default: false)",
                    "True One: Omnipotent Execution - multi-hit / area / logic-kill / fallback erasure",
                    "（游戏内绑定按键后也可用该键临时开关；两者都为开才生效）")
            .define("htrue_execution", false);

    /** 真者祂：磁界（自动吸取周围物品与经验球）—— 默认关闭 */
    public static final ForgeConfigSpec.BooleanValue HTRUE_MAGNET_ITEMS = BUILDER
            .comment("真者祂：15 磁界 —— 每 10 tick 把 16 格内的掉落物与经验球拉到脚下 (default: false)",
                    "True One: 15 Magnet Field - pull nearby dropped items and XP orbs (default: false)")
            .define("htrue_magnet_items", false);

    /** 真者祂：万有（击杀掉落 ×10 / 挖掘经验 ×10）—— 默认关闭 */
    public static final ForgeConfigSpec.BooleanValue HTRUE_MAGNET_LOOT = BUILDER
            .comment("真者祂：97 万有 —— 击杀掉落物品数量 ×10、挖掘掉落经验 ×10 (default: false)",
                    "True One: 97 Myriad - x10 loot on kills and x10 block-break XP (default: false)")
            .define("htrue_magnet_loot", false);

    /**
     * 遗迹生成（区块加载时生成§小遗迹宝箱）—— <b>默认关闭</b>。
     *
     * <p>它是此前"传送到未探索区域后服务端硬死锁、无法退出世界"的元凶：
     * 区块加载事件里做世界读写会造成区块生成重入死锁。现在即使打开也已改为
     * "只入队、在正常 tick 里执行"，但仍默认关闭以彻底排除风险。
     */
    public static final ForgeConfigSpec.BooleanValue RUIN_GENERATION = BUILDER
            .comment("区块加载时生成小遗迹/宝箱 (default: false)",
                    "Generate small ruins/chests when chunks load (default: false)",
                    "⚠ 默认关闭：开启后仍有性能风险；排查卡顿时请保持 false")
            .define("ruin_generation", false);

    /**
     * 三个 boss 竞技场自动逻辑总开关 —— <b>默认关闭</b>：
     * 关闭时靠近/传送到场地不会投放水晶、不建圆环、不跑仪式、不做任何扫描；
     * 需要打 boss 时再在配置里改为 true。
     */
    public static final ForgeConfigSpec.BooleanValue BOSS_ARENA_ENABLED = BUILDER
            .comment("三个 boss 竞技场自动逻辑（水晶/圆环/仪式/场地改造）(default: false)",
                    "Boss arena automation: crystal / rings / ritual / terrain (default: false)",
                    "默认关闭：防止传送到 arena 区域时自动触发生成；打 boss 前改为 true")
            .define("boss_arena_enabled", false);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private DivineBeastConfig() {
    }

    /** 在 mod 构造期调用：把配置注册到模组列表。 */
    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC, "divinebeast-common.toml");
    }
}
