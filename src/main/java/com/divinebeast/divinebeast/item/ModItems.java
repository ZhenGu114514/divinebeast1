package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.DivineBeastMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 物品注册中心。
 *
 * <p>命名对照（内部 id —— 游戏内中文名，均写在语言文件里）：
 *
 * <p><b>核心饰品</b>（各自放入同名槽位 divine / beast）：
 * <pre>
 *   deity —— 『祂』       beast —— 『兽』
 * </pre>
 *
 * <p><b>祂系 · 「时刻」饰品</b>（佩戴『祂』后解锁同名槽位）：
 * <pre>
 *   nonexist_nonexist —— 不存在不存在时刻
 *   nonexist_exist    —— 不存在存在时刻
 *   maybe_exist       —— 可能存在存在时刻
 *   exist_exist       —— 已存在存在时刻
 *   impossible_nonexist —— 不可能存在不可能存在时刻
 * </pre>
 *
 * <p><b>兽系 · 「法则」饰品</b>（佩戴『兽』后解锁同名槽位）：
 * <pre>
 *   supreme —— 至高     wisdom —— 智慧     life —— 生命
 *   chaos   —— 混沌     self   —— 自我     devour —— 吞噬
 *   samsara —— 轮回
 * </pre>
 */
public final class ModItems {

    private ModItems() {
    }

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, DivineBeastMod.MOD_ID);

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DivineBeastMod.MOD_ID);

    // ------------------------------------------------------------------
    // 核心饰品（佩戴后解锁各自体系）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> DEITY =
            ITEMS.register("deity", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> BEAST =
            ITEMS.register("beast", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));

    // ------------------------------------------------------------------
    // 祂系 · 「时刻」饰品（5 件）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> NONEXIST_NONEXIST =
            ITEMS.register("nonexist_nonexist", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> NONEXIST_EXIST =
            ITEMS.register("nonexist_exist", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> MAYBE_EXIST =
            ITEMS.register("maybe_exist", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> EXIST_EXIST =
            ITEMS.register("exist_exist", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> IMPOSSIBLE_NONEXIST =
            ITEMS.register("impossible_nonexist", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));

    // ------------------------------------------------------------------
    // 兽系 · 「法则」饰品（7 件）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SUPREME =
            ITEMS.register("supreme", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> WISDOM =
            ITEMS.register("wisdom", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> LIFE =
            ITEMS.register("life", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> CHAOS =
            ITEMS.register("chaos", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> SELF =
            ITEMS.register("self", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> DEVOUR =
            ITEMS.register("devour", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));
    public static final RegistryObject<Item> SAMSARA =
            ITEMS.register("samsara", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));

    // ------------------------------------------------------------------
    // 证悟系 · 进阶链（祂者初 → 救赎 → 祂者极 → 本心）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> HE_FIRST =
            ITEMS.register("he_first", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));   // 祂者初
    public static final RegistryObject<Item> PERCEPTION =
            ITEMS.register("perception", () -> new DivineBeastItem(DivineBeastItem.curioProperties())); // 感知
    public static final RegistryObject<Item> CONSCIOUSNESS =
            ITEMS.register("consciousness", () -> new DivineBeastItem(DivineBeastItem.curioProperties())); // 意识
    public static final RegistryObject<Item> REBELLION =
            ITEMS.register("rebellion", () -> new DivineBeastItem(DivineBeastItem.curioProperties())); // 反叛
    public static final RegistryObject<Item> REDEMPTION =
            ITEMS.register("redemption", () -> new DivineBeastItem(DivineBeastItem.curioProperties())); // 救赎（阶段物品）
    public static final RegistryObject<Item> HE_EXTREME =
            ITEMS.register("he_extreme", () -> new DivineBeastItem(DivineBeastItem.curioProperties())); // 祂者极
    public static final RegistryObject<Item> GRIEF =
            ITEMS.register("grief", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));     // 悲
    public static final RegistryObject<Item> PAIN =
            ITEMS.register("pain", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));     // 伤
    public static final RegistryObject<Item> TRUE_HEART =
            ITEMS.register("true_heart", () -> new DivineBeastItem(DivineBeastItem.curioProperties())); // 本心
    public static final RegistryObject<Item> HE_TRUE =
            ITEMS.register("he_true", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));    // 真者祂

    // ------------------------------------------------------------------
    // 懦弱的抉择（安全饰品，装备在 Curios 通用 curio 槽）
    // ------------------------------------------------------------------
    /** 懦弱的抉择：进入世界即自动获得并装备，装备期间无效『祂』与『兽』的一切诅咒负面 */
    public static final RegistryObject<Item> COWARD_CHOICE =
            ITEMS.register("coward_choice", () -> new DivineBeastItem(DivineBeastItem.curioProperties()));

    // ------------------------------------------------------------------
    // 三个中立 boss 的材料体系：同名方块 → 锭 → 武器 / 盔甲
    // （外观分别借用 铁 / 金 / 下界合金 的原版贴图与盔甲材质，不额外做美术资源）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SELF_BLOCK_ITEM = ITEMS.register("self_block",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.SELF_BLOCK.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> BEAST_BLOCK_ITEM = ITEMS.register("beast_block",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.BEAST_BLOCK.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> HE_BLOCK_ITEM = ITEMS.register("he_block",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.HE_BLOCK.get(),
                    new Item.Properties()));

    public static final RegistryObject<Item> SELF_INGOT =
            ITEMS.register("self_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BEAST_INGOT =
            ITEMS.register("beast_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> HE_INGOT =
            ITEMS.register("he_ingot", () -> new Item(new Item.Properties()));

    // 伤害数值 = 1（玩家空手基础）+ 材质加成（我 2 / 兽 1 / 祂 4 / 三相 4，见 ModTiers）+ 这里的 attackDamageModifier
    // 因此 我 111 / 兽 222 / 祂 333 / 三相 999 对应的 modifier 分别是 108 / 220 / 328 / 994。
    // 武器 / 工具全部改用自有材质 ModTiers：耐久统一 10000、挖掘等级统一 4（原版最高）。
    public static final RegistryObject<Item> SELF_SWORD = ITEMS.register("self_sword",
            () -> new SwordItem(ModTiers.SELF, 108, -2.4F, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_SWORD = ITEMS.register("beast_sword",
            () -> new SwordItem(ModTiers.BEAST, 220, -2.4F, new Item.Properties()));
    public static final RegistryObject<Item> HE_SWORD = ITEMS.register("he_sword",
            () -> new SwordItem(ModTiers.HE, 328, -2.4F, new Item.Properties()));

    public static final RegistryObject<Item> SELF_HELMET = ITEMS.register("self_helmet",
            () -> new ArmorItem(ModArmorMaterials.SELF, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> SELF_CHESTPLATE = ITEMS.register("self_chestplate",
            () -> new ArmorItem(ModArmorMaterials.SELF, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> SELF_LEGGINGS = ITEMS.register("self_leggings",
            () -> new ArmorItem(ModArmorMaterials.SELF, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> SELF_BOOTS = ITEMS.register("self_boots",
            () -> new ArmorItem(ModArmorMaterials.SELF, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static final RegistryObject<Item> BEAST_HELMET = ITEMS.register("beast_helmet",
            () -> new ArmorItem(ModArmorMaterials.BEAST, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_CHESTPLATE = ITEMS.register("beast_chestplate",
            () -> new ArmorItem(ModArmorMaterials.BEAST, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_LEGGINGS = ITEMS.register("beast_leggings",
            () -> new ArmorItem(ModArmorMaterials.BEAST, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_BOOTS = ITEMS.register("beast_boots",
            () -> new ArmorItem(ModArmorMaterials.BEAST, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static final RegistryObject<Item> HE_HELMET = ITEMS.register("he_helmet",
            () -> new ArmorItem(ModArmorMaterials.HE, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> HE_CHESTPLATE = ITEMS.register("he_chestplate",
            () -> new ArmorItem(ModArmorMaterials.HE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> HE_LEGGINGS = ITEMS.register("he_leggings",
            () -> new ArmorItem(ModArmorMaterials.HE, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> HE_BOOTS = ITEMS.register("he_boots",
            () -> new ArmorItem(ModArmorMaterials.HE, ArmorItem.Type.BOOTS, new Item.Properties()));

    // ------------------------------------------------------------------
    // 三相：三锭合一 → 三相锭 → 三相武器 / 三相盔甲
    // 「三相」装备拥有三套下级（我 / 兽 / 祂）的全部效果
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> THREE_PHASE_INGOT =
            ITEMS.register("three_phase_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_SWORD = ITEMS.register("three_phase_sword",
            () -> new SwordItem(ModTiers.THREE_PHASE, 994, -2.2F, new Item.Properties()));   // 999 伤害
    public static final RegistryObject<Item> THREE_PHASE_HELMET = ITEMS.register("three_phase_helmet",
            () -> new ArmorItem(ModArmorMaterials.THREE_PHASE, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_CHESTPLATE = ITEMS.register("three_phase_chestplate",
            () -> new ArmorItem(ModArmorMaterials.THREE_PHASE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_LEGGINGS = ITEMS.register("three_phase_leggings",
            () -> new ArmorItem(ModArmorMaterials.THREE_PHASE, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_BOOTS = ITEMS.register("three_phase_boots",
            () -> new ArmorItem(ModArmorMaterials.THREE_PHASE, ArmorItem.Type.BOOTS, new Item.Properties()));

    // 三相工具全套（自有材质：三色棱镜钢 + 三色光点）
    public static final RegistryObject<Item> THREE_PHASE_PICKAXE = ITEMS.register("three_phase_pickaxe",
            () -> new PickaxeItem(ModTiers.THREE_PHASE, 2, -2.8F, new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_AXE = ITEMS.register("three_phase_axe",
            () -> new AxeItem(ModTiers.THREE_PHASE, 7.0F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_SHOVEL = ITEMS.register("three_phase_shovel",
            () -> new ShovelItem(ModTiers.THREE_PHASE, 2.5F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> THREE_PHASE_HOE = ITEMS.register("three_phase_hoe",
            () -> new HoeItem(ModTiers.THREE_PHASE, -1, -1.0F, new Item.Properties()));

    // ------------------------------------------------------------------
    // 同名工具全套（镐 / 斧 / 锹 / 锄）—— 用各自的锭合成
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SELF_PICKAXE = ITEMS.register("self_pickaxe",
            () -> new PickaxeItem(ModTiers.SELF, 1, -2.8F, new Item.Properties()));
    public static final RegistryObject<Item> SELF_AXE = ITEMS.register("self_axe",
            () -> new AxeItem(ModTiers.SELF, 6.0F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> SELF_SHOVEL = ITEMS.register("self_shovel",
            () -> new ShovelItem(ModTiers.SELF, 1.5F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> SELF_HOE = ITEMS.register("self_hoe",
            () -> new HoeItem(ModTiers.SELF, -2, -1.0F, new Item.Properties()));

    public static final RegistryObject<Item> BEAST_PICKAXE = ITEMS.register("beast_pickaxe",
            () -> new PickaxeItem(ModTiers.BEAST, 1, -2.8F, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_AXE = ITEMS.register("beast_axe",
            () -> new AxeItem(ModTiers.BEAST, 6.0F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_SHOVEL = ITEMS.register("beast_shovel",
            () -> new ShovelItem(ModTiers.BEAST, 1.5F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_HOE = ITEMS.register("beast_hoe",
            () -> new HoeItem(ModTiers.BEAST, -2, -1.0F, new Item.Properties()));

    public static final RegistryObject<Item> HE_PICKAXE = ITEMS.register("he_pickaxe",
            () -> new PickaxeItem(ModTiers.HE, 1, -2.8F, new Item.Properties()));
    public static final RegistryObject<Item> HE_AXE = ITEMS.register("he_axe",
            () -> new AxeItem(ModTiers.HE, 6.0F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> HE_SHOVEL = ITEMS.register("he_shovel",
            () -> new ShovelItem(ModTiers.HE, 1.5F, -3.0F, new Item.Properties()));
    public static final RegistryObject<Item> HE_HOE = ITEMS.register("he_hoe",
            () -> new HoeItem(ModTiers.HE, -2, -1.0F, new Item.Properties()));

    // ------------------------------------------------------------------
    // 建筑的台阶 / 楼梯 / 墙（三种材料各一套）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SELF_STAIRS_ITEM = ITEMS.register("self_stairs",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.SELF_STAIRS.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> SELF_SLAB_ITEM = ITEMS.register("self_slab",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.SELF_SLAB.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> SELF_WALL_ITEM = ITEMS.register("self_wall",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.SELF_WALL.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> BEAST_STAIRS_ITEM = ITEMS.register("beast_stairs",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.BEAST_STAIRS.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> BEAST_SLAB_ITEM = ITEMS.register("beast_slab",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.BEAST_SLAB.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> BEAST_WALL_ITEM = ITEMS.register("beast_wall",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.BEAST_WALL.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> HE_STAIRS_ITEM = ITEMS.register("he_stairs",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.HE_STAIRS.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> HE_SLAB_ITEM = ITEMS.register("he_slab",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.HE_SLAB.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> HE_WALL_ITEM = ITEMS.register("he_wall",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.HE_WALL.get(),
                    new Item.Properties()));

    // ------------------------------------------------------------------
    // 指路罗盘：指南针 + 一圈 8 个对应物品（我=绿宝石 / 兽=熟猪排 / 祂=泥土）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SELF_COMPASS = ITEMS.register("self_compass",
            () -> new BossCompassItem(com.divinebeast.divinebeast.boss.DivineBoss.Kind.SELF,
                    new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> BEAST_COMPASS = ITEMS.register("beast_compass",
            () -> new BossCompassItem(com.divinebeast.divinebeast.boss.DivineBoss.Kind.BEAST,
                    new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> HE_COMPASS = ITEMS.register("he_compass",
            () -> new BossCompassItem(com.divinebeast.divinebeast.boss.DivineBoss.Kind.HE,
                    new Item.Properties().stacksTo(1)));

    // ------------------------------------------------------------------
    // 三个 boss 的传送器：对应罗盘 + 下界之星合成，右键直接传送到基岩平台/场地
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SELF_TELEPORTER = ITEMS.register("self_teleporter",
            () -> new ArenaTeleporterItem(com.divinebeast.divinebeast.boss.DivineBoss.Kind.SELF));
    public static final RegistryObject<Item> BEAST_TELEPORTER = ITEMS.register("beast_teleporter",
            () -> new ArenaTeleporterItem(com.divinebeast.divinebeast.boss.DivineBoss.Kind.BEAST));
    public static final RegistryObject<Item> HE_TELEPORTER = ITEMS.register("he_teleporter",
            () -> new ArenaTeleporterItem(com.divinebeast.divinebeast.boss.DivineBoss.Kind.HE));

    // ------------------------------------------------------------------
    // 第 1 批：粒子体系（虚粒 / 实粒）材料
    // ------------------------------------------------------------------
    // 粒子材料：右键食用可换取技能点（同时仍可作合成材料）
    public static final RegistryObject<Item> VOID_PARTICLE =
            ITEMS.register("void_particle", () -> new SkillPointItem(1));
    public static final RegistryObject<Item> VOID_DUST =
            ITEMS.register("void_dust", () -> new SkillPointItem(2));
    public static final RegistryObject<Item> REAL_PARTICLE =
            ITEMS.register("real_particle", () -> new SkillPointItem(1));
    public static final RegistryObject<Item> SPINNING_REAL_PARTICLE =
            ITEMS.register("spinning_real_particle", () -> new SkillPointItem(3));
    public static final RegistryObject<Item> DUAL_PARTICLE_CORE =
            ITEMS.register("dual_particle_core", () -> new SkillPointItem(5));
    public static final RegistryObject<Item> MYTH_TEAR =
            ITEMS.register("myth_tear", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CHITIN =
            ITEMS.register("chitin", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPIRIT_CRYSTAL =
            ITEMS.register("spirit_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SINGULARITY_CORE =
            ITEMS.register("singularity_core", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TRANSCENDENCE_PROOF =
            ITEMS.register("transcendence_proof", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ERA_PAGE =
            ITEMS.register("era_page", () -> new Item(new Item.Properties()));

    // ------------------------------------------------------------------
    // 第 1 批：三瓶一次性药剂（右键饮用）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> EMOTION_SURGE_TONIC = ITEMS.register("emotion_surge_tonic",
            () -> new TonicItem(ModEffects.EMOTION_SURGE, 20 * 60, 0));
    public static final RegistryObject<Item> VOID_STILL_TONIC = ITEMS.register("void_still_tonic",
            () -> new TonicItem(ModEffects.VOID_STILL, 20 * 90, 0));
    public static final RegistryObject<Item> REAL_AFFINITY_TONIC = ITEMS.register("real_affinity_tonic",
            () -> new TonicItem(ModEffects.REAL_AFFINITY, 20 * 90, 1));

    // ------------------------------------------------------------------
    // 第 1 批：5 个饰品（属性加成由 NewCurios 挂载，需 Curios 前置）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> EMOTION_RESONATOR = ITEMS.register("emotion_resonator",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RECYCLE_SUPPRESSOR = ITEMS.register("recycle_suppressor",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MYTH_RELIC = ITEMS.register("myth_relic",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> VOID_SEA_BOTTLE = ITEMS.register("void_sea_bottle",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SUPREME_LOVE = ITEMS.register("supreme_love",
            () -> new Item(new Item.Properties().stacksTo(1)));

    /** 第 3 批：三柱神祭品（三 boss 均进入交易形态后可召唤三柱神） */
    public static final RegistryObject<Item> PILLAR_SUMMON = ITEMS.register("pillar_summon",
            () -> new PillarSummonItem());

    /** 第 22 批：银之匙（黑曜石 + 钻石合成，召唤三柱神之二「智慧」） */
    public static final RegistryObject<Item> SILVER_KEY = ITEMS.register("silver_key",
            () -> new SilverKeyItem());

    /** 第 4 批增强：虚界裂隙（右键自由进出虚界，非死亡方式进入无负面效果） */
    public static final RegistryObject<Item> VOID_RIFT = ITEMS.register("void_rift",
            () -> new VoidRiftItem());

    // ------------------------------------------------------------------
    // 第 5 批：时间机器方块物品 + 记忆胶片
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> TIME_CORE_ITEM = ITEMS.register("time_core",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.TIME_CORE.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> TIME_PLATFORM_ITEM = ITEMS.register("time_platform",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.TIME_PLATFORM.get(),
                    new Item.Properties()));
    public static final RegistryObject<Item> MEMORY_FILM = ITEMS.register("memory_film",
            () -> new MemoryFilmItem());

    /** 第 6 批：纪元祭坛方块物品 */
    public static final RegistryObject<Item> ERA_ALTAR_ITEM = ITEMS.register("era_altar",
            () -> new BlockItem(com.divinebeast.divinebeast.block.ModBlocks.ERA_ALTAR.get(),
                    new Item.Properties()));

    // ------------------------------------------------------------------
    // 第 6 批增强：阵营祭品（右键增加对应阵营声望）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> MYTH_OFFERING = ITEMS.register("myth_offering",
            () -> new FactionOfferingItem(0, 5));
    public static final RegistryObject<Item> MACHINE_OFFERING = ITEMS.register("machine_offering",
            () -> new FactionOfferingItem(1, 5));
    public static final RegistryObject<Item> ALIEN_OFFERING = ITEMS.register("alien_offering",
            () -> new FactionOfferingItem(2, 5));

    // ------------------------------------------------------------------
    // 第 7 批：终局 BOSS 召唤物 + 图鉴
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> BLACKHOLE_SUMMON = ITEMS.register("blackhole_summon",
            () -> new BossSummonItem(0));
    public static final RegistryObject<Item> TRANSCENDER_SUMMON = ITEMS.register("transcender_summon",
            () -> new BossSummonItem(1));
    public static final RegistryObject<Item> SUPREME_SUMMON = ITEMS.register("supreme_summon",
            () -> new BossSummonItem(2));
    public static final RegistryObject<Item> BESTIARY = ITEMS.register("bestiary",
            () -> new BestiaryItem());

    /** 第 7 批第 2 部分：乐土钥匙（右键进出乐土维度） */
    public static final RegistryObject<Item> PARADISE_KEY = ITEMS.register("paradise_key",
            () -> new ParadiseKeyItem());

    // ------------------------------------------------------------------
    // 三个中立 boss 的刷怪蛋（野外那三只由 BossArena 自动在 1000 格外召唤；
    // 刷怪蛋只是为了方便你随时手动召唤来测试，不会触发清场铺地）
    // ------------------------------------------------------------------
    public static final RegistryObject<Item> SELF_BOSS_SPAWN_EGG =
            ITEMS.register("self_boss_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    com.divinebeast.divinebeast.boss.ModEntities.SELF_BOSS,
                    0x3FA34D, 0xB9F6CA, new Item.Properties()));
    public static final RegistryObject<Item> BEAST_BOSS_SPAWN_EGG =
            ITEMS.register("beast_boss_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    com.divinebeast.divinebeast.boss.ModEntities.BEAST_BOSS,
                    0xC1440E, 0xFFD8B0, new Item.Properties()));
    public static final RegistryObject<Item> HE_BOSS_SPAWN_EGG =
            ITEMS.register("he_boss_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    com.divinebeast.divinebeast.boss.ModEntities.HE_BOSS,
                    0x8B5A2B, 0xE8D8B0, new Item.Properties()));

    // ------------------------------------------------------------------
    // 全部物品（用于创造模式标签等）
    // ------------------------------------------------------------------
    /** 祂系「时刻」饰品（顺序与槽位/效果索引一一对应：nonexist_nonexist…impossible_nonexist） */
    public static final List<RegistryObject<Item>> MOMENT_ITEMS = List.of(
            NONEXIST_NONEXIST, NONEXIST_EXIST, MAYBE_EXIST, EXIST_EXIST, IMPOSSIBLE_NONEXIST);

    public static final List<RegistryObject<Item>> ALL_ITEMS = List.of(
            DEITY, BEAST,
            NONEXIST_NONEXIST, NONEXIST_EXIST, MAYBE_EXIST, EXIST_EXIST, IMPOSSIBLE_NONEXIST,
            SUPREME, WISDOM, LIFE, CHAOS, SELF, DEVOUR, SAMSARA,
            HE_FIRST, PERCEPTION, CONSCIOUSNESS, REBELLION, REDEMPTION, HE_EXTREME, GRIEF, PAIN, TRUE_HEART,
            HE_TRUE,
            COWARD_CHOICE,
            SELF_BLOCK_ITEM, BEAST_BLOCK_ITEM, HE_BLOCK_ITEM,
            SELF_INGOT, BEAST_INGOT, HE_INGOT,
            SELF_SWORD, BEAST_SWORD, HE_SWORD,
            SELF_HELMET, SELF_CHESTPLATE, SELF_LEGGINGS, SELF_BOOTS,
            BEAST_HELMET, BEAST_CHESTPLATE, BEAST_LEGGINGS, BEAST_BOOTS,
            HE_HELMET, HE_CHESTPLATE, HE_LEGGINGS, HE_BOOTS,
            THREE_PHASE_INGOT, THREE_PHASE_SWORD,
            THREE_PHASE_HELMET, THREE_PHASE_CHESTPLATE, THREE_PHASE_LEGGINGS, THREE_PHASE_BOOTS,
            THREE_PHASE_PICKAXE, THREE_PHASE_AXE, THREE_PHASE_SHOVEL, THREE_PHASE_HOE,
            SELF_PICKAXE, SELF_AXE, SELF_SHOVEL, SELF_HOE,
            BEAST_PICKAXE, BEAST_AXE, BEAST_SHOVEL, BEAST_HOE,
            HE_PICKAXE, HE_AXE, HE_SHOVEL, HE_HOE,
            SELF_STAIRS_ITEM, SELF_SLAB_ITEM, SELF_WALL_ITEM,
            BEAST_STAIRS_ITEM, BEAST_SLAB_ITEM, BEAST_WALL_ITEM,
            HE_STAIRS_ITEM, HE_SLAB_ITEM, HE_WALL_ITEM,
            SELF_COMPASS, BEAST_COMPASS, HE_COMPASS,
            SELF_TELEPORTER, BEAST_TELEPORTER, HE_TELEPORTER,
            VOID_PARTICLE, VOID_DUST, REAL_PARTICLE, SPINNING_REAL_PARTICLE, DUAL_PARTICLE_CORE,
            MYTH_TEAR, CHITIN, SPIRIT_CRYSTAL, SINGULARITY_CORE, TRANSCENDENCE_PROOF, ERA_PAGE,
            EMOTION_SURGE_TONIC, VOID_STILL_TONIC, REAL_AFFINITY_TONIC,
            EMOTION_RESONATOR, RECYCLE_SUPPRESSOR, MYTH_RELIC, VOID_SEA_BOTTLE, SUPREME_LOVE,
            PILLAR_SUMMON, SILVER_KEY, VOID_RIFT, TIME_CORE_ITEM, TIME_PLATFORM_ITEM, MEMORY_FILM, ERA_ALTAR_ITEM,
            MYTH_OFFERING, MACHINE_OFFERING, ALIEN_OFFERING,
            BLACKHOLE_SUMMON, TRANSCENDER_SUMMON, SUPREME_SUMMON, BESTIARY, PARADISE_KEY,
            SELF_BOSS_SPAWN_EGG, BEAST_BOSS_SPAWN_EGG, HE_BOSS_SPAWN_EGG);

    public static final RegistryObject<CreativeModeTab> TAB =
            TABS.register("divinebeast_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.divinebeast"))
                    .icon(() -> new ItemStack(DEITY.get()))
                    .displayItems((parameters, output) ->
                            ALL_ITEMS.forEach(holder -> output.accept(new ItemStack(holder.get()))))
                    .build());

    /** 挂载两个 DeferredRegister 到 mod 事件总线（在 @Mod 构造函数中调用）。 */
    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
