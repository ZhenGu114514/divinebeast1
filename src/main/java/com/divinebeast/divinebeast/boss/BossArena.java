package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.net.ArenaInfoMessage;
import com.divinebeast.divinebeast.net.BigTitleMessage;
import com.divinebeast.divinebeast.net.CircleRenderMessage;
import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.net.ShakeScreenMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 三个 boss 的选址、召唤仪式与竞技场维护。
 *
 * <p><b>完整流程（1.7.24 起）</b>
 * <ol>
 *   <li>选址：距世界中心 1000~1400 格；选好后把坐标同步给所有玩家（罗盘 HUD 用）。</li>
 *   <li>玩家进入 300 格内 → 在坐标点的<b>300 格高空</b>生成一枚<b>末影水晶</b>
 *       （地狱除外：取"上方基岩上三格"）。</li>
 *   <li>打碎水晶 → <b>半径 100 的圆形法阵</b>在<b>水晶那个高度（≈300）</b>展开：
 *       由多道<b>圆、三角形、四边形、五边形、六边形、八边形、十二边形</b>叠成，
 *       <b>顺向与逆向同时旋转</b>；同时用<b>粒子喷流</b>把地面场地清空（清到建筑高度上限）。</li>
 *   <li>随后地面<b>中心 10×10 区域像瀑布一样向下倾倒场地材料</b>（高 / 中 / 落地三个高度都有粒子，
 *       落地处炸开方块碎屑），台面按"由中心向外"的顺序铺开，直到整个圆盘完成。</li>
 *   <li>台面完成后：<b>半径 5 的粒子光柱</b>（极密）升起 + <b>屏幕抖动</b>，
 *       同时生成该 boss 与场地的<b>圆锥尖刺</b>（底部着地、尖端朝上）。</li>
 *   <li>光柱持续 <b>10 秒</b>；再过 <b>5 秒</b>，法阵<b>从外向内</b>渐渐消散。</li>
 *   <li>最后在<b>所有玩家屏幕</b>上打出白色粗体大字『我』/『兽』/『祂』（几乎占满屏幕）。</li>
 * </ol>
 *
 * <p><b>场地材质（只用完整方块，随机混铺）</b>：我＝石砖/闪长岩/安山岩/深板岩系；兽＝下界砖+石英系；
 * 祂＝末地石砖+紫珀。尖刺是底部着地、尖端朝上的圆锥，散布在半径 50~100 的环带内。
 * 完成之后每 20 秒把场内缺失的方块按原样补齐。
 */
public final class BossArena {

    private static final Logger LOGGER = LogManager.getLogger();

    // ---- 选址 ----
    private static final int MIN_DISTANCE = 1000;
    private static final int MAX_DISTANCE = 1400;
    /** 玩家水平距离小于该值时开始投放水晶 / 推进仪式 */
    private static final double TRIGGER_DISTANCE = 300.0D;
    /** 场地半径（格） */
    public static final int RADIUS = 100;

    // ---- 召唤流程阶段（与 BossArenaData.phase 对应）----
    private static final int PHASE_NONE = 0;
    private static final int PHASE_SITE = 1;
    private static final int PHASE_CRYSTAL = 2;
    private static final int PHASE_RITUAL = 3;
    private static final int PHASE_DONE = 4;

    // ---- 仪式节奏 ----
    /** 法阵展开（纯粒子）时长 */
    private static final int INTRO_TICKS = 40;
    /** 光柱时长：10 秒 */
    private static final int PILLAR_TICKS = 200;
    /** 法阵由外向内消散：5 秒 */
    private static final int FADE_TICKS = 100;
    /** 全屏大字持续：5 秒 */
    private static final int TITLE_TICKS = 100;
    /** 半径 5 的光柱 */
    private static final double PILLAR_RADIUS = 5.0D;
    /** 光柱粒子高度 */
    private static final int PILLAR_HEIGHT = 24;

    // ---- 吸收 / 悬空方块圆环 ----
    /** 吸收阶段至少持续 30 秒（600 tick） */
    private static final int ABSORB_MIN_TICKS = 600;
    /** 吸收时每 tick 最多检查多少个格子（防止一 tick 扫完整个场地） */
    private static final int ABSORB_EXAMINE_PER_TICK = 20000;
    /** 每 tick 最多打出的倾斜光束数量 */
    private static final int BEAM_MAX_PER_TICK = 8;
    /** 每根光束最多画多少个粒子（控制包量） */
    private static final int BEAM_POINTS = 40;
    /** 光束粒子消失后，方块才出现在圆环上（延迟 tick） */
    private static final int RING_ARRIVE_DELAY = 10;
    /** 每 tick 最多有多少块方块抵达圆环 */
    private static final int RING_ARRIVE_PER_TICK = 48;
    /** 悬浮方块上限：不设限（被挖掉的方块必须全部出现在圆环上） */
    private static final int ORBIT_CAP = Integer.MAX_VALUE;
    /** 初始 5 个环（满足"至少 5 环"） */
    private static final int ORBIT_INITIAL_RINGS = 5;
    private static final double ORBIT_MIN_RADIUS = 25.0D;
    private static final double ORBIT_MAX_RADIUS = 100.0D;
    /** 每个环是"圆柱环"：横截面半径 3 格（管状，一个截面约 29 个方块） */
    private static final double RING_TUBE_RADIUS = 3.0D;
    /** 相邻环中心线最小间距：3（本环管半径）+ 3（间隙）+ 3（邻环管半径）= 9 */
    private static final double RING_MIN_GAP = 9.0D;
    /** 安全上限（只防死循环：方块再多也会继续加环，不看"容量上限"） */
    private static final int RING_SAFETY_MAX_RINGS = 512;
    private static final double RING_SAFETY_MAX_RADIUS = 4096.0D;
    /** 每个环的倾斜角（度）：内环平放、越往外越倾斜 */
    private static final double ORBIT_MAX_TILT = 28.0D;
    /** 圆环在竖直方向上按半径铺开的总高度（格）：保证相邻环不会上下重叠 */
    private static final double RING_VERTICAL_SPAN = 60.0D;
    /** 每块被挖掉的方块 → 圆环上的多少块（1 = 一丝不少，逐块对应） */
    private static final int ORBIT_MULTIPLIER = 1;
    /** 圆柱环横截面：所有 (径向偏移, 竖直偏移)，满足 dr² + dy² ≤ 3² */
    private static final int[][] RING_TUBE = buildRingTube();

    private static int[][] buildRingTube() {
        int r = (int) Math.floor(RING_TUBE_RADIUS);
        java.util.List<int[]> cells = new ArrayList<>();
        for (int dy = -r; dy <= r; dy++) {
            for (int dr = -r; dr <= r; dr++) {
                if (dr * dr + dy * dy <= RING_TUBE_RADIUS * RING_TUBE_RADIUS) {
                    cells.add(new int[]{dr, dy});
                }
            }
        }
        return cells.toArray(new int[0][]);
    }

    /** 圆柱环的管半径分段：0 = 细环（1 格）；1/2/3 = 横截面半径 1/2/3 的管 */
    private static final int[][] RING_TUBE_STAGE0 = {{0, 0}};

    private static int[][] stageCells(int stage) {
        if (stage <= 0) {
            return RING_TUBE_STAGE0;
        }
        int clamped = Math.min(3, stage);
        java.util.List<int[]> cells = new ArrayList<>();
        for (int[] cell : RING_TUBE) {
            if (cell[0] * cell[0] + cell[1] * cell[1] <= clamped * clamped) {
                cells.add(cell);
            }
        }
        return cells.toArray(new int[0][]);
    }
    /** 开场最少造这么多块，保证 5 个环都成形 */
    private static final int ORBIT_BASE_FILL = 400;
    /** 场地厚度（5 格） */
    private static final int FLOOR_DEPTH = 5;
    /** 建造结束后总清理：每 tick 检查多少个格子 */
    private static final int CLEANUP_CHECKS_PER_TICK = 30000;

    // ---- 施工预算 ----
    private static final int CHUNKS_PER_TICK = 1;
    private static final int COLUMNS_PER_TICK = 1024;
    private static final int CLEAR_CHECKS_PER_TICK = 60000;
    /** 生成过程中每 tick 清理多少列的水 / 岩浆（每列清台面以下 16 格） */
    private static final int FLUID_COLUMNS_PER_TICK = 512;
    private static final int SPIKE_BLOCKS_PER_TICK = 8000;
    private static final int REFILL_CHECKS_PER_TICK = 8000;
    private static final int REFILL_INTERVAL_TICKS = 400;

    // ---- 尖刺：底部着地、尖端朝上的圆锥，散布在半径 50~100 的环带里 ----
    private static final double SPIKE_INNER_RADIUS = 50.0D;
    private static final int SPIKE_MIN_COUNT = 80;
    private static final int SPIKE_MAX_COUNT = 140;
    private static final double SPIKE_MIN_BASE_RADIUS = 2.0D;
    private static final double SPIKE_MAX_BASE_RADIUS = 6.0D;
    private static final int SPIKE_MIN_HEIGHT = 6;
    private static final int SPIKE_MAX_HEIGHT = 24;
    /** 尖刺向内倾斜的幅度（尖端比根部更靠近圆心多少格） */
    private static final double SPIKE_MIN_LEAN = 10.0D;
    private static final double SPIKE_MAX_LEAN = 45.0D;

    /** 非地狱维度：末影水晶固定生成的高度（"300 格高"） */
    private static final int CRYSTAL_HEIGHT = 300;
    /** 浇注阶段每 tick 铺的列数（比清场慢很多，好让"材料瀑布"看得见） */
    private static final int POUR_COLUMNS_PER_TICK = 256;

    /** 粒子只发给这个距离内的玩家（字节级开销控制） */
    private static final double PARTICLE_RANGE = 384.0D;

    /** 「我」场地底座：石制（只含石砖系，不含闪长岩 / 安山岩 / 深板岩） */
    private static final Block[] SELF_PALETTE = {
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
            Blocks.CHISELED_STONE_BRICKS
    };
    /** 「兽」场地底座：下界砖制（全部是下界砖系） */
    private static final Block[] BEAST_PALETTE = {
            Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS,
            Blocks.RED_NETHER_BRICKS
    };
    /** 「祂」场地底座：末地石制（末地石 / 末地石砖） */
    private static final Block[] HE_PALETTE = {
            Blocks.END_STONE, Blocks.END_STONE_BRICKS
    };

    /** 底座上的点缀同心圆用的"其他材质"（与各自底座材质不同） */
    private static final Block[] SELF_DECOR = {
            Blocks.POLISHED_DIORITE, Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES,
            Blocks.POLISHED_DEEPSLATE, Blocks.QUARTZ_BLOCK
    };
    private static final Block[] BEAST_DECOR = {
            Blocks.QUARTZ_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.QUARTZ_BRICKS,
            Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ
    };
    private static final Block[] HE_DECOR = {
            Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR
    };

    private static Block[] decorFor(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> SELF_DECOR;
            case BEAST -> BEAST_DECOR;
            case HE -> HE_DECOR;
        };
    }

    /**
     * 底座上的装饰：一圈圈<b>间距不均匀、带断口</b>的同心圆，用与底座不同的材质点缀。
     * 最小的圈半径 ≥ 10 格；不在装饰圈上时返回 null（用底座材质）。
     */
    private static BlockState decorBlock(DivineBoss.Kind kind, long seed, int centerX, int centerZ,
                                         int x, int z) {
        Block[] decor = decorFor(kind);
        int dx = x - centerX;
        int dz = z - centerZ;
        double dist = Math.sqrt((double) dx * dx + (double) dz * dz);
        if (dist < 9.5D) {
            return null;   // 中心 10 格内不画装饰圈
        }
        java.util.Random random = new java.util.Random(seed ^ 0x5DEECE66DL);
        double radius = 10.0D + random.nextDouble() * 5.0D;   // 最小一圈 ≥ 10 格
        int ring = 0;
        while (radius <= RADIUS - 8.0D) {
            double width = 0.5D;
            int dash = 3 + random.nextInt(4);
            int gap = 2 + random.nextInt(3);
            double phase = random.nextDouble() * 360.0D;
            if (Math.abs(dist - radius) <= width) {
                double angle = Math.toDegrees(Math.atan2(dz, dx));
                double frac = ((angle + phase) / 360.0D + 1.0D) % 1.0D;
                int cells = Math.max(8, (int) Math.round(Math.PI * 2.0D * radius / (dash + gap)));
                int cell = (int) Math.floor(frac * cells);
                if (cell % (dash + gap) < dash) {
                    return decor[ring % decor.length].defaultBlockState();
                }
            }
            radius += 6.0D + random.nextDouble() * 13.0D;   // 圈与圈的间距不均匀
            ring++;
        }
        // 末地：没有装饰圈的位置也随机换成末地各种方块 → 场地更杂乱、不那么规律
        return endChaosBlock(kind, seed, x, z);
    }

    /**
     * 末地场地"杂乱化"：用末地原有的石质方块（末地石 / 末地石砖）加黑曜石，
     * 以"块状噪声"随机成片替换，约 70% 的地面会变成深浅不一的斑块，看起来更杂乱。
     */
    private static BlockState endChaosBlock(DivineBoss.Kind kind, long seed, int x, int z) {
        if (kind != DivineBoss.Kind.HE) {
            return null;
        }
        // 先用大格子（4×4 一片）决定这一片是否换材质，再用坐标哈希决定换成哪种
        int cellX = Math.floorDiv(x, 4);
        int cellZ = Math.floorDiv(z, 4);
        long cellHash = seed ^ (cellX * 341873128712L) ^ (cellZ * 132897987541L) ^ 0x2545F4914F6CDD1DL;
        if (Math.floorMod(cellHash, 100L) >= 70L) {
            return null;   // 约 70% 的片区被替换
        }
        long blockHash = seed ^ (x * 73856093L) ^ (z * 19349663L) ^ 0x5DEECE66DL;
        // 有约 15% 的点额外强制换成黑曜石，形成零散黑斑
        if (Math.floorMod(blockHash, 100L) < 15L) {
            return Blocks.OBSIDIAN.defaultBlockState();
        }
        Block[] palette = HE_CHAOS_PALETTE;
        int index = (int) Math.floorMod(blockHash / 100L, (long) palette.length);
        return palette[index].defaultBlockState();
    }

    /** 末地杂乱地面用的方块：末地石 / 末地石砖 / 黑曜石。 */
    private static final Block[] HE_CHAOS_PALETTE = {
            Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.OBSIDIAN
    };

    /** 「我」：只有纯石头 / 圆石算"石制基材"（闪长岩 / 安山岩 / 深板岩都不算） */
    private static final Block[] SELF_SOURCES = {
            Blocks.STONE, Blocks.COBBLESTONE
    };
    /** 「兽」：下界岩 → 下界砖，下界石英矿 → 石英 */
    private static final Block[] BEAST_SOURCES = {
            Blocks.NETHERRACK, Blocks.NETHER_QUARTZ_ORE, Blocks.SOUL_SAND, Blocks.SOUL_SOIL
    };
    /** 「祂」：末地石 → 末地石砖 */
    private static final Block[] HE_SOURCES = {
            Blocks.END_STONE, Blocks.OBSIDIAN
    };

    /** 施工 / 仪式进度（内存态，丢失后从头重来，结果幂等） */
    private static final Map<ResourceKey<Level>, Summon> SUMMONS = new HashMap<>();
    /** 补齐进度 */
    private static final Map<ResourceKey<Level>, RefillJob> REFILLS = new HashMap<>();

    /** 末地：水晶打碎前预先建好的 5 个圆柱环（打碎后会被仪式"接管"为初始圆环） */
    private static final Map<ResourceKey<Level>, EndRingPrebuild> END_PREBUILDS = new HashMap<>();
    /** 被"传送到高空俯视"的玩家：这段时间内不掉落伤害（tick 计数） */
    private static final Map<java.util.UUID, Integer> NO_FALL_TICKS = new HashMap<>();
    /** 末地圆环可用方块：末地石 / 紫珀 / 黑曜石 + 矿物块（不含植物，避免失去支撑后掉落） */
    private static final Block[] END_RING_PALETTE = {
            Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK,
            Blocks.PURPUR_PILLAR, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN,
            Blocks.END_ROD, Blocks.SEA_LANTERN, Blocks.AMETHYST_BLOCK,
            Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK
    };
    /** 主世界预建圆环：地形 / 结构 + 矿物与矿物块（不含花草树叶，避免掉落物） */
    private static final Block[] SELF_RING_PALETTE = {
            Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.MYCELIUM,
            Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.CLAY, Blocks.MOSS_BLOCK,
            Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.GRANITE,
            Blocks.DIORITE, Blocks.ANDESITE, Blocks.DEEPSLATE,
            Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG,
            Blocks.OAK_PLANKS, Blocks.BIRCH_PLANKS, Blocks.SPRUCE_PLANKS,
            // 矿物与矿物块
            Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE,
            Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE,
            Blocks.COAL_BLOCK, Blocks.IRON_BLOCK, Blocks.COPPER_BLOCK, Blocks.GOLD_BLOCK,
            Blocks.REDSTONE_BLOCK, Blocks.LAPIS_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK,
            Blocks.RAW_IRON_BLOCK, Blocks.RAW_COPPER_BLOCK, Blocks.RAW_GOLD_BLOCK,
            // 海底神殿 / 结构装饰
            Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.SEA_LANTERN,
            Blocks.BRICKS, Blocks.BOOKSHELF, Blocks.HAY_BLOCK, Blocks.MELON, Blocks.PUMPKIN,
            Blocks.PACKED_ICE, Blocks.TERRACOTTA, Blocks.GLASS, Blocks.WHITE_WOOL
    };
    /** 下界预建圆环：下界岩石 / 矿物与矿物块（不含植物类方块） */
    private static final Block[] BEAST_RING_PALETTE = {
            Blocks.NETHERRACK, Blocks.SOUL_SAND, Blocks.SOUL_SOIL,
            Blocks.GLOWSTONE, Blocks.SHROOMLIGHT, Blocks.MAGMA_BLOCK,
            Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN,
            Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BASALT,
            Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS,
            Blocks.GILDED_BLACKSTONE, Blocks.BONE_BLOCK,
            Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS,
            Blocks.RED_NETHER_BRICKS,
            // 矿物与矿物块
            Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.ANCIENT_DEBRIS,
            Blocks.QUARTZ_BLOCK, Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ,
            Blocks.GOLD_BLOCK, Blocks.RAW_GOLD_BLOCK
    };

    /** 各维度预建圆环使用的方块集合。 */
    private static Block[] ringPaletteFor(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> SELF_RING_PALETTE;
            case BEAST -> BEAST_RING_PALETTE;
            case HE -> END_RING_PALETTE;
        };
    }
    /** 已经预先建好、等待仪式接管的维度 */
    private static final java.util.Set<ResourceKey<Level>> END_PREBUILT_READY = new java.util.HashSet<>();

    private BossArena() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(BossArena::onLevelTick);
        MinecraftForge.EVENT_BUS.addListener(BossArena::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossArena::onBossDeath);
        MinecraftForge.EVENT_BUS.addListener(BossArena::onPlayerDeath);
        // 登录时把三个维度的场地坐标推给客户端（罗盘 HUD）
        MinecraftForge.EVENT_BUS.addListener(BossArena::onPlayerLogin);
    }

    // ==================================================================
    // 开局初始化（每个世界、每个维度只做一次）
    // ==================================================================

    private static int bootstrapStep;
    private static MinecraftServer bootstrapServer;

    /**
     * 世界加载后的前三个 tick，依次为主世界 / 地狱 / 末地做开局初始化：
     * <b>只选址 + 生成半径 5 的基岩平台 + 末影水晶</b>，其余（圆环、场地改造、
     * 清理、仪式）一概不做——那些只在玩家打碎水晶之后才开始。
     *
     * <p>这样罗盘 HUD 一进世界就能看到坐标，也不需要传送器或先打凋零。
     */
    private static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        if (server != bootstrapServer) {
            bootstrapServer = server;
            bootstrapStep = 0;
        }
        if (bootstrapStep >= 3) {
            return;
        }
        ServerLevel level = switch (bootstrapStep) {
            case 0 -> server.getLevel(Level.OVERWORLD);
            case 1 -> server.getLevel(Level.NETHER);
            default -> server.getLevel(Level.END);
        };
        bootstrapStep++;
        if (level == null) {
            return;
        }
        DivineBoss.Kind kind = kindFor(level.dimension());
        if (kind == null) {
            return;
        }
        BossArenaData data = BossArenaData.of(level);
        if (data.bootstrapped()) {
            return;
        }
        // 第一次进入这个世界：默认开启竞技场自动逻辑（除非玩家用命令显式关过）
        BossArenaData root = BossArenaData.of(server.overworld());
        if (!root.hasAutoSetting()) {
            root.setAutoEnabled(true);
        }
        ensureSite(level, data);
        // 只生成基岩平台 + 末影水晶：不建圆环、不改造地形、不做任何扫描
        if (data.phase() == 0 || data.phase() == PHASE_SITE) {
            int cx = data.siteX();
            int cz = data.siteZ();
            // 平台半径 5：把可能覆盖到的 1~4 个区块同步加载好（只此一次，不扩散）
            for (int bx = cx - 5; bx <= cx + 5; bx += 16) {
                for (int bz = cz - 5; bz <= cz + 5; bz += 16) {
                    level.getChunk(bx >> 4, bz >> 4);
                }
            }
            placeCrystal(level, data, kind);
        }
        data.setBootstrapped(true);
        LOGGER.info("[divinebeast] {} 开局初始化完成：基岩平台 + 末影水晶已就位（其余场地内容等打碎水晶后再生）",
                level.dimension().location());
    }

    // ==================================================================
    // 事件
    // ==================================================================

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sendArenaInfo(player);
            // 第 25 批：重进世界 / 切维度回来时，若仪式正在进行，补发法阵开始消息
            // （防止客户端漏包、或仪式开始时玩家不在线导致法阵一直不显示）
            MinecraftServer server = player.getServer();
            if (server == null) {
                return;
            }
            for (ResourceKey<Level> key : new ResourceKey[]{Level.OVERWORLD, Level.NETHER, Level.END}) {
                DivineBoss.Kind kind = kindFor(key);
                ServerLevel level = server.getLevel(key);
                if (kind == null || level == null || player.level() != level) {
                    continue;
                }
                BossArenaData data = BossArenaData.of(level);
                if (data.phase() == PHASE_RITUAL) {
                    Networking.sendToPlayer(player, new CircleRenderMessage(kind.ordinal(),
                            data.siteX(), data.siteZ(), circleY(data), true));
                }
            }
        }
    }

    /**
     * 玩家在与『祂』战斗期间死亡：祂的计时<b>重新回到上限，但上限本身减少 10 秒</b>（最低 10 秒）。
     */
    private static void onPlayerDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)
                || player.level().isClientSide) {
            return;
        }
        for (DivineBoss boss : player.level().getEntitiesOfClass(DivineBoss.class,
                player.getBoundingBox().inflate(128.0D))) {
            if (boss.kind() == DivineBoss.Kind.HE && boss.isProvoked()) {
                boss.onFighterDeath();
            }
        }
    }

    /**
     * 死亡事件统一入口：非分身的 boss 每一次"倒下"都交给 {@link DivineBoss#onDefeated} 结算。
     * 战斗真正结束（第 1 次被击败）后，该 boss 之后的重生都进入"交易形态"。
     */
    private static void onBossDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof DivineBoss boss) || boss.level().isClientSide) {
            return;
        }
        if (boss.isClone()) {
            return;   // 『我』的分身该死就死
        }
        ServerLevel serverLevel = boss.level() instanceof ServerLevel sl ? sl : null;
        BossArenaData data = serverLevel == null ? null : BossArenaData.of(serverLevel);
        boolean firstDefeat = data != null && !data.pacified();
        Entity killer = event.getSource().getEntity();
        boolean combatOver = boss.onDefeated(killer == null ? null : killer.getDisplayName());
        if (firstDefeat) {
            // 第一次死亡：立刻进入交易形态 —— 不再攻击、且无法受到任何伤害
            data.setPacified(true);
            boss.setPacified(true);
            LOGGER.info("[divinebeast] {} 已被首次击败 → 进入交易形态（免疫伤害 / 不攻击 / 只能交易）",
                    boss.getDisplayName().getString());
            broadcast(serverLevel, Component.translatable("divinebeast.msg.boss.pacified",
                    boss.getDisplayName()));
        }
        if (!combatOver) {
            event.setCanceled(true);
            return;
        }
    }

    /**
     * 场地半径 {@link #RADIUS} 内的掉落物：每 10 秒清一次。
     * <b>只保留模组物品</b>（boss 掉落的武器 / 方块也都是模组物品），其它掉落物一律清除。
     */
    private static void clearArenaDrops(ServerLevel level, BossArenaData data) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double baseY = Double.isNaN(data.arenaY()) ? 64.0D : data.arenaY();
        // 只扫场地附近一小段高度，不再横跨整个世界高度
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                cx - RADIUS, baseY - 64.0D, cz - RADIUS,
                cx + RADIUS, baseY + 128.0D, cz + RADIUS);
        int removed = 0;
        for (net.minecraft.world.entity.item.ItemEntity item
                : level.getEntitiesOfClass(
                        net.minecraft.world.entity.item.ItemEntity.class, box)) {
            net.minecraft.world.item.ItemStack stack = item.getItem();
            if (!stack.isEmpty() && isModItem(stack)) {
                continue;   // 模组物品 / boss 掉落：保留
            }
            item.discard();
            removed++;
        }
        if (removed > 0) {
            LOGGER.info("[divinebeast] {} 场地内清除了 {} 个非模组掉落物",
                    level.dimension().location(), removed);
        }
    }

    /** 判断物品是否属于本模组（divinebeast 命名空间）。 */
    private static boolean isModItem(net.minecraft.world.item.ItemStack stack) {
        net.minecraft.resources.ResourceLocation id =
                net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && com.divinebeast.divinebeast.DivineBeastMod.MOD_ID.equals(id.getNamespace());
    }

    /** 该维度对应哪个 boss；不是这三个维度则返回 null。 */
    public static DivineBoss.Kind kindFor(ResourceKey<Level> dimension) {
        if (Level.OVERWORLD.equals(dimension)) {
            return DivineBoss.Kind.SELF;
        }
        if (Level.NETHER.equals(dimension)) {
            return DivineBoss.Kind.BEAST;
        }
        if (Level.END.equals(dimension)) {
            return DivineBoss.Kind.HE;
        }
        return null;
    }

    /**
     * 本世界竞技场自动逻辑是否启用：
     * 优先读存档里显式开关（用传送器/命令设置，存入主世界数据），
     * 没有显式设置时跟随配置文件 {@code boss_arena_enabled}（默认 false）。
     */
    public static boolean automationEnabled(ServerLevel level) {
        BossArenaData root = BossArenaData.of(level.getServer().overworld());
        if (root.hasAutoSetting()) {
            return root.isAutoEnabled();
        }
        try {
            return com.divinebeast.divinebeast.DivineBeastConfig.BOSS_ARENA_ENABLED.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 显式设置本世界竞技场自动逻辑开关（传入任意维度，实际存在主世界数据里）。 */
    public static void setAutomationEnabled(ServerLevel anyLevel, boolean enabled) {
        BossArenaData.of(anyLevel.getServer().overworld()).setAutoEnabled(enabled);
    }

    /** 若该维度还没选址则立即选址（传送器/命令用）。 */
    public static void ensureSite(ServerLevel level, BossArenaData data) {
        if (!data.isChosen()) {
            chooseSite(level, data);
        }
    }

    // ==================================================================
    // 主循环
    // ==================================================================

    private static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        DivineBoss.Kind kind = kindFor(level.dimension());
        if (kind == null) {
            return;
        }
        // 总开关：默认关闭；用传送器/命令可为本世界打开（存档持久化）
        if (!automationEnabled(level)) {
            return;
        }
        // 高空俯视的玩家：持续清空坠落距离，落地前不掉伤害
        tickNoFallProtection(level);
        BossArenaData data = BossArenaData.of(level);
        // 只有附近有玩家时才做维护扫描：远离场地时零开销
        boolean near = anyPlayerNear(level, data);
        // 场地内掉落物：每 5 秒清一次（仅附近有玩家）
        if (near && level.getGameTime() % 100L == 0L) {
            clearArenaDrops(level, data);
        }
        // 每个 boss 只能存在一个（刷怪蛋召唤的除外）：仅附近有玩家时检查（避免全图扫描）
        if (near && level.getGameTime() % 20L == 0L) {
            cullDuplicateBosses(level);
        }
        // 老存档兼容：以前"已召唤"的竞技场直接视为完成
        if (data.isSpawned() && data.phase() != PHASE_DONE) {
            data.setPhase(PHASE_DONE);
        }
        // 被击败后 10 秒：在原位重新凝聚
        if (data.respawnAt() > 0L) {
            if (level.getGameTime() >= data.respawnAt()) {
                respawnBoss(level, kind, data);
            }
            return;
        }
        switch (data.phase()) {
            case PHASE_DONE -> tickDone(level, kind, data);
            case PHASE_SITE -> {
                if (anyPlayerNear(level, data)) {
                    placeCrystal(level, data, kind);
                }
            }
            case PHASE_CRYSTAL -> {
                if (anyPlayerNear(level, data)) {
                    tickCrystal(level, data);
                }
            }
            case PHASE_RITUAL -> {
                // 仪式只在附近有玩家时推进：玩家远离时暂停（不扫描、不清场）
                if (near) {
                    tickRitual(level, kind, data);
                }
            }
            default -> chooseSite(level, data);
        }
    }

    /**
     * 同类 boss 全局唯一：分身以外、且不是玩家用刷怪蛋召唤的多余 boss 一律立刻清除。
     * 保留"最早生成的那一只"（entity id 最小），其余 {@code discard()} 掉（不走掉落/觉醒结算）。
     */
    private static void cullDuplicateBosses(ServerLevel level) {
        // 只扫描玩家附近（不再用 ±3000 万格的全图 AABB：那种查询会让主线程卡死）
        java.util.List<DivineBoss> bosses = new java.util.ArrayList<>();
        for (ServerPlayer player : level.players()) {
            bosses.addAll(level.getEntitiesOfClass(DivineBoss.class,
                    player.getBoundingBox().inflate(96.0D)));
        }
        if (bosses.size() <= 1) {
            return;
        }
        // 去重（同一实体可能被多个玩家的范围重复收集）
        java.util.LinkedHashMap<Integer, DivineBoss> unique = new java.util.LinkedHashMap<>();
        for (DivineBoss boss : bosses) {
            unique.putIfAbsent(boss.getId(), boss);
        }
        bosses = new java.util.ArrayList<>(unique.values());
        bosses.removeIf(boss -> boss.isClone() || boss.isSpawnedByEgg() || boss.isRemoved());
        if (bosses.size() <= 1) {
            return;
        }
        bosses.sort(java.util.Comparator.comparingInt(net.minecraft.world.entity.Entity::getId));
        for (int i = 1; i < bosses.size(); i++) {
            DivineBoss extra = bosses.get(i);
            LOGGER.info("[divinebeast] {} 检测到多余的同类 boss，已立刻清除（同类唯一）",
                    extra.getDisplayName().getString());
            extra.discard();
        }
    }

    /** 完成后的常规维护：每 20 秒补齐场地 + 每 2 秒检查圆环中心水晶。 */
    private static void tickDone(ServerLevel level, DivineBoss.Kind kind, BossArenaData data) {
        if (!anyPlayerNear(level, data)) {
            return;
        }
        tickRingCrystal(level, data);
        if (level.getGameTime() % REFILL_INTERVAL_TICKS == 0) {
            REFILLS.put(level.dimension(), new RefillJob());
        }
        RefillJob refill = REFILLS.get(level.dimension());
        if (refill == null) {
            return;
        }
        try {
            if (advanceRefill(level, kind, data, refill)) {
                REFILLS.remove(level.dimension());
            }
        } catch (Throwable t) {
            LOGGER.error("[divinebeast] boss 竞技场补齐异常", t);
            REFILLS.remove(level.dimension());
        }
    }

    // ==================================================================
    // 选址 / 水晶
    // ==================================================================

    private static void chooseSite(ServerLevel level, BossArenaData data) {
        double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
        double distance = MIN_DISTANCE + level.getRandom().nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
        int x = (int) Math.round(Math.cos(angle) * distance);
        int z = (int) Math.round(Math.sin(angle) * distance);
        data.choose(x, z);
        data.setPhase(PHASE_SITE);
        LOGGER.info("[divinebeast] {} 的 boss 竞技场选址: ({}, {})", level.dimension().location(), x, z);
        for (ServerPlayer player : level.players()) {
            sendArenaInfo(player);
        }
    }

    private static boolean anyPlayerNear(ServerLevel level, BossArenaData data) {
        double limit = TRIGGER_DISTANCE * TRIGGER_DISTANCE;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - (data.siteX() + 0.5D);
            double dz = player.getZ() - (data.siteZ() + 0.5D);
            if (dx * dx + dz * dz <= limit) {
                return true;
            }
        }
        return false;
    }

    /** 在坐标点的最高格投放末影水晶（地狱＝上方基岩上三格）。 */
    private static void placeCrystal(ServerLevel level, BossArenaData data, DivineBoss.Kind kind) {
        int x = data.siteX();
        int z = data.siteZ();
        int y = crystalY(level, x, z);
        // 水晶出现前先把上一场可能残留的圆环方块清掉：细环必须等水晶被打碎后才开始建
        clearLeftoverRings(level, data);
        // 场地生成前：水晶下方 5 格生成一个半径 5 的基岩圆形平台
        buildBedrockPad(level, x, y - 5, z);
        EndCrystal crystal = new EndCrystal(level, x + 0.5D, y, z + 0.5D);
        crystal.setShowBottom(false);
        level.addFreshEntity(crystal);
        data.setCrystal(crystal.getUUID(), y);
        data.setPhase(PHASE_CRYSTAL);
        // 所有维度：水晶打碎前先建 5 个"本世界方块"的圆柱环；
        // 预先确定台面高度，圆环高度才和之后仪式一致
        int expectedY0 = (Level.OVERWORLD.equals(level.dimension()) || Level.END.equals(level.dimension()))
                ? FLOOR_DEPTH - 1
                : findGround(level, x, z);
        data.setArenaY(expectedY0 + 1.0D);
        // 第 17 批：圆环改为"打碎水晶后才开始建"，水晶阶段不再预建
        END_PREBUILDS.remove(level.dimension());
        END_PREBUILT_READY.remove(level.dimension());
        broadcast(level, Component.translatable("divinebeast.msg.boss.crystal", bossName(kind)));
        LOGGER.info("[divinebeast] {} 场地的末影水晶已投放于 ({}, {}, {})",
                level.dimension().location(), x, y, z);
    }

    /** 水晶投放前清理可能残留的圆环方块（按初始 5 环几何位置清一遍）。 */
    private static void clearLeftoverRings(ServerLevel level, BossArenaData data) {
        Summon temp = new Summon();
        resetRings(temp);
        clearRings(level, data, temp);
        temp.ringRadii.clear();
        temp.ringStage.clear();
        temp.ringUsed.clear();
        temp.ringSlots.clear();
    }

    /** 水晶下方 5 格的半径 5 基岩圆盘（传送器的落点 / 场地生成前的落脚点）。 */
    private static void buildBedrockPad(ServerLevel level, int centerX, int y, int centerZ) {
        int radius = 5;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                BlockPos pos = new BlockPos(centerX + dx, y, centerZ + dz);
                if (!level.hasChunk(Math.floorDiv(pos.getX(), 16),
                        Math.floorDiv(pos.getZ(), 16))) {
                    continue;
                }
                level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 2);
            }
        }
        LOGGER.info("[divinebeast] {} 已在 ({}, {}, {}) 生成半径 {} 的基岩平台",
                level.dimension().location(), centerX, y, centerZ, radius);
    }

    /** 水晶所在高度：主世界 / 末地固定 <b>300 格高</b>。
     * 地狱：Java 版可以在地狱基岩层上方放置实体，所以同样放到"建筑上限附近"
     * （通常 254 格），同时保证不低于顶层基岩之上三格。
     */
    private static int crystalY(ServerLevel level, int x, int z) {
        int limit = level.getMaxBuildHeight() - 2;
        int target = Math.min(CRYSTAL_HEIGHT, limit);
        if (!Level.NETHER.equals(level.dimension())) {
            return target;
        }
        int ceiling = level.getMinBuildHeight();
        for (int y = limit; y > level.getMinBuildHeight(); y--) {
            if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.BEDROCK)) {
                ceiling = y;
                break;
            }
        }
        return Math.min(limit, Math.max(ceiling + 3, target));
    }

    /** 等水晶被打碎；一旦消失就开启仪式。 */
    private static void tickCrystal(ServerLevel level, BossArenaData data) {
        Entity crystal = data.crystalUuid() == null ? null : level.getEntity(data.crystalUuid());
        if (crystal != null && crystal.isAlive()) {
            return;   // 还在等
        }
        data.clearCrystal();
        data.setPhase(PHASE_RITUAL);
        SUMMONS.put(level.dimension(), new Summon());
        // 第 17 批：水晶打碎后才开始建造 5 个圆柱环；环建完之前不做场地改造
        END_PREBUILT_READY.remove(level.dimension());
        END_PREBUILDS.put(level.dimension(), new EndRingPrebuild());
        broadcast(level, Component.translatable("divinebeast.msg.rings_build"));
        // 法阵改由客户端自绘发光线条：这里只通知客户端"开始画"
        Networking.sendToAll(new CircleRenderMessage(kindFor(level.dimension()) == null ? 0
                : kindFor(level.dimension()).ordinal(), data.siteX(), data.siteZ(), circleY(data), true));
        broadcast(level, Component.translatable("divinebeast.msg.boss.ritual"));
        LOGGER.info("[divinebeast] {} 的召唤仪式开始", level.dimension().location());
    }

    // ==================================================================
    // 仪式：法阵 → 清场 → 浇注 → 光柱 → 消散 → 大字
    // ==================================================================

    private static final int STAGE_INTRO = 0;
    /** 吸收：法阵中心向下打粒子束，逐个让场地方块消失（越来越快，总时长 ≥30 秒） */
    private static final int STAGE_ABSORB = 1;
    /** 浇注：法阵上空的方块圆环一边旋转一边下降，一块块落下铺成台面 */
    private static final int STAGE_POUR = 2;
    private static final int STAGE_PILLAR = 3;
    private static final int STAGE_FADE = 4;
    private static final int STAGE_TITLE = 5;
    private static final int STAGE_DONE = 6;
    /** 兜底：仪式中途出异常就跳过所有演出，直接把场地建完并召唤 boss */
    private static final int STAGE_FALLBACK = 7;
    /** 建造结束后的总清理：半径 100 内、从底座往上，凡不是本次建造出来的方块全部清掉 */
    private static final int STAGE_CLEANUP = 8;

    private static void tickRitual(ServerLevel level, DivineBoss.Kind kind, BossArenaData data) {
        Summon summon = SUMMONS.computeIfAbsent(level.dimension(), key -> new Summon());
        // 第 25 批：仪式进行中每 2 秒补发一次法阵开始消息，
        // 避免客户端漏包 / 重进世界后法阵不显示（客户端收到后只是重新置为激活状态）
        if (level.getGameTime() % 40L == 0L && summon.stage < STAGE_FADE) {
            CircleRenderMessage circle = new CircleRenderMessage(kind.ordinal(),
                    data.siteX(), data.siteZ(), circleY(data), true);
            for (ServerPlayer player : level.players()) {
                Networking.sendToPlayer(player, circle);
            }
        }
        // 末地：就算水晶提前被打碎，也继续把预建的 5 个圆柱环建完（不清理重建）
        advanceEndRingPrebuild(level, data, kind);
        try {
            switch (summon.stage) {
                case STAGE_INTRO -> {
                    emitCircle(level, kind, data, summon.timer);
                    // 圆环已在 tickRitual 顶部推进；建完 5 个圆柱环后才进入场地改造
                    boolean ringsReady = END_PREBUILT_READY.contains(level.dimension());
                    if (++summon.timer >= INTRO_TICKS && ringsReady) {
                        summon.stage = STAGE_ABSORB;
                        summon.timer = 0;
                        beginAbsorb(level, kind, data, summon);
                    }
                }
                case STAGE_ABSORB -> {
                    emitCircle(level, kind, data, summon.timer);
                    // 吸收 + 光束散去后方块抵达圆环（圆环是真实方块，不需要每 tick 更新位置）
                    boolean scanned = absorbTick(level, kind, data, summon);
                    Job job = summon.job;
                    summon.timer++;
                    summon.clock++;
                    // 第 19 批：流体不再单独扫第二遍（以前要等固体挖完、圆环建完才清流体，
                    // 既拖时间又卡）——现在同一列里固体和流体一起清完就直接进入浇注
                    if (scanned && summon.timer >= ABSORB_MIN_TICKS) {
                        summon.stage = STAGE_POUR;
                        summon.timer = 0;
                        LOGGER.info("[divinebeast] {} 吸收完成（圆环 {} 块 / {} 环），开始浇注台面",
                                level.dimension().location(), summon.orbitCells.size(),
                                summon.ringRadii.size());
                    }
                }
                case STAGE_POUR -> {
                    emitCircle(level, kind, data, summon.timer);
                    boolean poured = pourTick(level, kind, data, summon);
                    // 还有方块在路上就继续让它们抵达圆环
                    arriveRingBlocks(level, data, summon, kind);
                    summon.timer++;
                    summon.clock++;
                    if (poured) {
                        summon.stage = STAGE_CLEANUP;
                        summon.timer = 0;
                        // 台面完成：停止旋转，多余的方块留在空中（不收回）
                        summon.rotationStopped = true;
                        // 结束后单独的全场地流体清扫从头开始
                        summon.job.fluidCursor = -1;
                    }
                }
                case STAGE_CLEANUP -> {
                    emitCircle(level, kind, data, summon.timer);
                    boolean cleaned = cleanupTick(level, kind, data, summon);
                    // 结束后单独再扫一遍全场地流体：建造期间可能还有外面渗进来的水/岩浆
                    boolean fluidSwept = sweepFluids(level, summon.job);
                    arriveRingBlocks(level, data, summon, kind);
                    summon.timer++;
                    if (cleaned && fluidSwept) {
                        summon.stage = STAGE_PILLAR;
                        summon.timer = 0;
                        startPillar(level, data);
                        LOGGER.info("[divinebeast] {} 场地总清理完成（半径 {} 内只保留本次建造之物，流体已全部清空）",
                                level.dimension().location(), RADIUS);
                    }
                }
                case STAGE_PILLAR -> {
                    emitCircle(level, kind, data, summon.timer);
                    emitPillar(level, data, summon.timer);
                    advanceSpikes(level, kind, data, summon);
                    // 环上还有没到的方块，继续让它们抵达（保证 5 个环一定摆出来）
                    arriveRingBlocks(level, data, summon, kind);
                    summon.timer++;
                    // 法阵必须等 boss 真正召出来之后才开始消散
                    if (summon.timer >= PILLAR_TICKS && summon.bossSpawned) {
                        summon.stage = STAGE_FADE;
                        summon.timer = 0;
                        // 法阵开始消散：通知客户端淡出
                        Networking.sendToAll(new CircleRenderMessage(kind.ordinal(),
                                data.siteX(), data.siteZ(), circleY(data), false));
                    }
                }
                case STAGE_FADE -> {
                    emitFadingCircle(level, kind, data, summon.timer);
                    if (++summon.timer >= FADE_TICKS) {
                        summon.stage = STAGE_TITLE;
                        summon.timer = 0;
                        // 字幕出现前：把半径 500 内的玩家全部传到中心正上方、俯视场地
                        teleportPlayersAbove(level, data);
                        // 所有人屏幕上打出该 boss 的白色大字
                        Networking.sendToAll(new BigTitleMessage(kind.ordinal(), TITLE_TICKS));
                        for (ServerPlayer player : level.players()) {
                            sendArenaInfo(player);
                        }
                    }
                }
                case STAGE_TITLE -> summon.stage = STAGE_DONE;
                case STAGE_FALLBACK -> {
                    emitCircle(level, kind, data, summon.timer);
                    if (fallbackTick(level, kind, data, summon)) {
                        summon.stage = STAGE_PILLAR;
                        summon.timer = 0;
                        summon.rotationStopped = true;
                        startPillar(level, data);
                    }
                    arriveRingBlocks(level, data, summon, kind);
                }
                default -> {
                    // 演出全部结束：标记完成，转入常规维护（每 20 秒补齐）
                    data.setSpawned(true);
                    data.setPhase(PHASE_DONE);
                    SUMMONS.remove(level.dimension());
                    // 召唤结束：在圆环中心放一颗末影水晶
                    spawnRingCrystal(level, data);
                }
            }
        } catch (Throwable t) {
            summon.failures++;
            LOGGER.error("[divinebeast] 召唤仪式异常（第 {} 次，改用快速建造兜底）", summon.failures, t);
            discardOrbiters(level, data, summon);
            if (summon.failures >= 3) {
                LOGGER.error("[divinebeast] 召唤仪式连续失败，放弃演出并结束仪式");
                data.setPhase(PHASE_DONE);
                SUMMONS.remove(level.dimension());
                Networking.sendToAll(new CircleRenderMessage(kind.ordinal(),
                        data.siteX(), data.siteZ(), circleY(data), false));
                return;
            }
            summon.stage = STAGE_FALLBACK;
            summon.timer = 0;
        }
    }

    /**
     * 兜底建造：跳过悬浮方块与粒子演出，用大预算直接【清场 → 铺地 → 尖刺 / 墙 → 召唤 boss】。
     * 任何一步出问题都还有外层 catch 兜着，至少保证场地和 boss 能出来。
     */
    private static boolean fallbackTick(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                        Summon summon) {
        if (!prepareJob(level, data, summon)) {
            return false;
        }
        Job job = summon.job;
        int maxY = level.getMaxBuildHeight() - 1;
        int minY = Math.max(level.getMinBuildHeight() + 1, job.y0 - 1);
        if (job.clearCursor < 0) {
            job.clearCursor = 0;
            job.clearY = maxY;
        }
        int budget = 300000;
        while (budget-- > 0 && job.clearCursor < job.columnsX.length) {
            BlockPos pos = new BlockPos(job.columnsX[job.clearCursor], job.clearY,
                    job.columnsZ[job.clearCursor]);
            if (!level.getBlockState(pos).isAir() && !summon.ringKeys.contains(pos.asLong())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            job.clearY--;
            if (job.clearY < minY) {
                job.clearCursor++;
                job.clearY = maxY;
            }
        }
        if (job.clearCursor < job.columnsX.length) {
            return false;
        }
        if (job.cursor < job.columnsX.length) {
            int place = 4000;
            while (place-- > 0 && job.cursor < job.columnsX.length) {
                int x = job.columnsX[job.cursor];
                int z = job.columnsZ[job.cursor];
                job.cursor++;
                BlockState decor = decorBlock(kind, job.seed, job.centerX, job.centerZ, x, z);
                BlockState state = decor != null ? decor
                        : pickSpikeBlock(kind, job.seed, x, job.y0, z);
                for (int layer = 0; layer < FLOOR_DEPTH; layer++) {
                    BlockPos pos = new BlockPos(x, job.y0 - layer, z);
                    level.setBlock(pos, state, 2);
                    job.protectedKeys.add(pos.asLong());
                }
            }
            return false;
        }
        advanceSpikes(level, kind, data, summon);
        return summon.bossSpawned;
    }

    /**
     * 吸收阶段开始：把上一次仪式可能留在空中的圆环方块清掉（按几何位置精确回收，
     * 不依赖任何实体），再先"造"一批方块把圆环摆起来 —— 这样即使场地上一块都吸不到，
     * 也至少有 5 个环。
     */
    private static void beginAbsorb(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                    Summon summon) {
        // 先确定台面高度：圆环高度取"法阵与场地正中间"，高度不知道就会算错位置
        prepareJob(level, data, summon);
        // 清掉上一轮仪式留在圆环中心的水晶
        double cy = orbitCenterY(data);
        if (!Double.isNaN(cy)) {
            net.minecraft.world.phys.AABB crystalBox = new net.minecraft.world.phys.AABB(
                    data.siteX() - 2.0D, cy - 3.0D, data.siteZ() - 2.0D,
                    data.siteX() + 3.0D, cy + 3.0D, data.siteZ() + 3.0D);
            for (net.minecraft.world.entity.boss.enderdragon.EndCrystal old
                    : level.getEntitiesOfClass(
                            net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, crystalBox)) {
                old.discard();
            }
        }
        // 三个维度都一样：水晶打碎后建好的 5 个圆柱环登记为初始圆环；
        // 仪式清出来的方块再去建"其余的环"
        summon.orbitCells.clear();
        summon.ringKeys.clear();
        summon.usableCells.clear();
        summon.pendingRing.clear();
        summon.job.protectedKeys.clear();
        summon.job.cleanCursor = -1;
        summon.job.fluidCursor = -1;
        resetRings(summon);
        adoptEndRings(data, summon, kind);
        END_PREBUILT_READY.remove(level.dimension());
        LOGGER.info("[divinebeast] {} 接管水晶打碎后建好的圆环（{} 环），清出的方块将用于其余环",
                level.dimension().location(), summon.ringRadii.size());
        LOGGER.info("[divinebeast] {} 法阵开始吸收场地（至少 {} tick，开场先摆 {} 块方块组成 {} 个环）",
                level.dimension().location(), ABSORB_MIN_TICKS, ORBIT_BASE_FILL,
                summon.ringRadii.size());
    }

    /** 按几何位置把圆环上的所有方块回收成空气（环是真实方块，不依赖实体）。 */
    private static void clearRings(ServerLevel level, BossArenaData data, Summon summon) {
        if (summon.ringRadii.isEmpty()) {
            resetRings(summon);
        }
        for (int ring = 0; ring < summon.ringRadii.size(); ring++) {
            int capacity = orbitSlotsFor(summon.ringRadii.get(ring))
                    * cellsPerSlot(summon, ring);
            for (int cell = 0; cell < capacity; cell++) {
                double[] pos = orbitPosition(summon, data, ring, cell);
                BlockPos target = BlockPos.containing(pos[0], pos[1], pos[2]);
                // 未加载的区块直接跳过：getBlockState 会强制加载/生成区块，
                // 场地周围上百个区块逐个同步生成会卡死服务端（传送后"区块停止加载"的元凶之一）
                if (!level.hasChunk(Math.floorDiv(target.getX(), 16),
                        Math.floorDiv(target.getZ(), 16))) {
                    continue;
                }
                if (!level.getBlockState(target).isAir()) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /**
     * 字幕出现前：把场地半径 500 内的玩家全部传送到中心正上方，
     * 水平方向在中心 10 格内随机分布，高度尽量比场地高 500 格
     * （受世界高度限制时取"建筑上限往下 6 格"），并让视角竖直向下俯视场地。
     */
    private static void teleportPlayersAbove(ServerLevel level, BossArenaData data) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double base = Double.isNaN(data.arenaY()) ? level.getSeaLevel() : data.arenaY();
        // 玩家可以待在世界高度上限之上：这里不做夹取，直接传到场地上方 500 格
        double y = base + 500.0D;
        double limitSq = 500.0D * 500.0D;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - cx;
            double dz = player.getZ() - cz;
            if (dx * dx + dz * dz > limitSq) {
                continue;
            }
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double dist = level.random.nextDouble() * 10.0D;
            double x = cx + Math.cos(angle) * dist;
            double z = cz + Math.sin(angle) * dist;
            float yaw = level.random.nextFloat() * 360.0F;
            player.connection.teleport(x, y, z, yaw, 90.0F);   // 俯视（pitch = 90）
            player.setYRot(yaw);
            player.setXRot(90.0F);
            player.setShiftKeyDown(false);
            player.resetFallDistance();
            // 坠落过程中不掉血（每 tick 清零坠落距离，直到落地）
            NO_FALL_TICKS.put(player.getUUID(), 2400);
        }
        LOGGER.info("[divinebeast] {} 字幕前已将半径 {} 内的玩家传送到中心上方（y={}）俯视",
                level.dimension().location(), (int) Math.sqrt(limitSq), (int) y);
    }

    /** 高空俯视保护：每 tick 把坠落距离清零，玩家落地/下线后自动移除。 */
    private static void tickNoFallProtection(ServerLevel level) {
        if (NO_FALL_TICKS.isEmpty()) {
            return;
        }
        java.util.Iterator<Map.Entry<java.util.UUID, Integer>> iterator =
                NO_FALL_TICKS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<java.util.UUID, Integer> entry = iterator.next();
            // 注意：Level#getPlayerByUUID 返回的是 Player，必须走 PlayerList 才能拿到 ServerPlayer
            ServerPlayer player = level.getServer() == null ? null
                    : level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.onGround() || entry.getValue() <= 0) {
                iterator.remove();
                continue;
            }
            player.resetFallDistance();
            entry.setValue(entry.getValue() - 1);
        }
    }

    /** 光柱开始：所有在该维度的玩家屏幕抖动 10 秒。 */
    private static void startPillar(ServerLevel level, BossArenaData data) {
        for (ServerPlayer player : level.players()) {
            Networking.sendToPlayer(player, new ShakeScreenMessage(PILLAR_TICKS));
        }
        broadcast(level, Component.translatable("divinebeast.msg.boss.pillar_rise",
                data.siteX(), data.siteZ()));
        LOGGER.info("[divinebeast] {} 光柱升起（{} tick）", level.dimension().location(), PILLAR_TICKS);
    }

    // ==================================================================
    // 吸收（法阵打光束 → 方块消失 → 悬空成环）→ 浇注（方块落下铺台面）
    // ==================================================================

    /** 准备施工数据：台面高度 / 区块 / 圆盘列；返回 true = 已就绪。 */
    private static boolean prepareJob(ServerLevel level, BossArenaData data, Summon summon) {
        Job job = summon.job;
        if (job.y0 == Integer.MIN_VALUE) {
            level.getChunk(data.siteX() >> 4, data.siteZ() >> 4);
            job.y0 = findGround(level, data.siteX(), data.siteZ());
            // 主世界：场地建在 y=0 层（5 格厚地面占 y=0~4，世界最底层 -64 在它下面）
            if (Level.OVERWORLD.equals(level.dimension())) {
                job.y0 = FLOOR_DEPTH - 1;
            }
            // 末地：场地紧贴最下方的建造极限（1.20.1 末地最低 y=0），地面占 y=0~4
            if (Level.END.equals(level.dimension())) {
                job.y0 = level.getMinBuildHeight() + FLOOR_DEPTH - 1;
            }
            if (Double.isNaN(data.arenaY())) {
                data.setArenaY(job.y0 + 1.0D);
            }
            LOGGER.info("[divinebeast] {} 仪式台面高度 y={}", level.dimension().location(), job.y0);
            // 圆环最高点不能顶到世界高度限制（地狱基岩上层不算，可以贴上限）
            int maxBuild = level.getMaxBuildHeight();
            summon.ringTopY = Level.NETHER.equals(level.dimension())
                    ? maxBuild - 2 : maxBuild - 12;
        }
        if (!job.chunksLoaded) {
            if (job.chunkWidth == 0) {
                int radiusChunks = RADIUS / 16 + 2;
                int centerCx = data.siteX() >> 4;
                int centerCz = data.siteZ() >> 4;
                job.minCx = centerCx - radiusChunks;
                job.minCz = centerCz - radiusChunks;
                job.maxCx = centerCx + radiusChunks;
                job.maxCz = centerCz + radiusChunks;
                job.chunkWidth = job.maxCx - job.minCx + 1;
                job.chunkTotal = job.chunkWidth * (job.maxCz - job.minCz + 1);
            }
            int budget = CHUNKS_PER_TICK;
            while (budget-- > 0 && job.chunkCursor < job.chunkTotal) {
                int cx = job.minCx + job.chunkCursor % job.chunkWidth;
                int cz = job.minCz + job.chunkCursor / job.chunkWidth;
                level.getChunk(cx, cz);
                job.chunkCursor++;
            }
            if (job.chunkCursor >= job.chunkTotal) {
                job.chunksLoaded = true;
                LOGGER.info("[divinebeast] {} 仪式区块已就绪（{} 个）",
                        level.dimension().location(), job.chunkTotal);
            }
            // 【BUGFIX】这里以前写的是 return job.chunksLoaded;
            // 所以"刚好加载完"的那一 tick 会直接返回 true，而 columnsX 还没初始化 →
            // absorbTick 里 job.columnsX.length 抛 NullPointerException（1.7.32 崩溃的根因）。
            if (!job.chunksLoaded) {
                return false;
            }
        }
        if (job.columnsX == null) {
            job.centerX = data.siteX();
            job.centerZ = data.siteZ();
            job.seed = arenaSeed(data);
            buildColumns(job);
        }
        return true;
    }

    /**
     * 吸收一 tick：法阵中心向下打粒子束，<b>每束让一块方块消失</b>，而且越来越快
     * （第 1 tick 消 1 块，之后每 10 tick 多消 1 块）；从<b>最中心、最高处</b>开始消。
     * 消失的方块会被送到"法阵与场地中间高度"的圆环上悬浮（不设上限）。
     *
     * @return true = 整个场地已经扫描并吸收完毕
     */
    private static boolean absorbTick(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                      Summon summon) {
        if (!prepareJob(level, data, summon)) {
            return false;
        }
        Job job = summon.job;
        int maxY = level.getMaxBuildHeight() - 1;
        // 关键：连"场地表层"一起吸收 —— 平坦地形的地面之上全是空气，
        // 只清地面以上会一块都吸不到，圆环自然永远是空的。
        int minY = Math.max(level.getMinBuildHeight() + 1, job.y0 - 1);
        // 流体清理深度：同一列里把台面以下的流体也一并清掉（不再等全部挖完再单独扫）
        int fluidMinY = Math.max(level.getMinBuildHeight() + 1, job.y0 - 32);
        if (job.clearCursor < 0) {
            job.clearCursor = 0;
            job.clearY = maxY;
        }
        int cleared = 0;
        int examined = 0;
        int beams = 0;
        while (examined < ABSORB_EXAMINE_PER_TICK
                && job.clearCursor < job.columnsX.length) {
            int x = job.columnsX[job.clearCursor];
            int z = job.columnsZ[job.clearCursor];
            int blockY = job.clearY;
            BlockPos pos = new BlockPos(x, blockY, z);
            BlockState state = level.getBlockState(pos);
            boolean belowFloor = blockY < minY;
            if (!state.isAir() && !summon.ringKeys.contains(pos.asLong())) {
                if (belowFloor) {
                    // 台面以下：固体保持不动，只把水 / 岩浆一起清掉（防止池子灌回来）
                    if (!state.getFluidState().isEmpty()) {
                        if (state.is(Blocks.WATER)) {
                            job.waterCleared++;
                        } else if (state.is(Blocks.LAVA)) {
                            job.lavaCleared++;
                        }
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                } else {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    if (state.is(Blocks.WATER)) {
                        job.waterCleared++;
                    } else if (state.is(Blocks.LAVA)) {
                        job.lavaCleared++;
                    }
                    // 每吸收一块：从法阵中心打出一道【倾斜光束】，终点就落在这块方块上
                    if (beams < BEAM_MAX_PER_TICK) {
                        emitBeam(level, data, x + 0.5D, blockY + 0.5D, z + 0.5D);
                        beams++;
                    }
                    // 流体（水/岩浆）只清掉、不参与圆环
                    if (state.getFluidState().isEmpty()) {
                        queueRingBlocks(summon, state);
                    }
                    cleared++;
                }
            }
            examined++;
            job.clearY--;
            if (job.clearY < fluidMinY) {
                job.clearCursor++;
                job.clearY = maxY;
            }
        }
        // 光束散掉之后，方块一块块出现在圆环上（随机分布到各环）
        arriveRingBlocks(level, data, summon, kind);
        return job.clearCursor >= job.columnsX.length;
    }

    /**
     * 清除过程中如果清掉了流体（水 / 岩浆），就在结束时把清掉<b>最多</b>的那种流体
     * <b>铺在最外侧圆环的方块上面</b>（一层流体、压在环的顶上，不替换环本身的方块）：
     * 于是外面的方块环上方多出一圈流体，往下流成瀑布。
     */
    private static void fillOuterRingWithFluid(ServerLevel level, DivineBoss.Kind kind,
                                               BossArenaData data, Summon summon, Job job) {
        if (job.waterCleared <= 0 && job.lavaCleared <= 0) {
            return;   // 范围内没有流体，不铺
        }
        Block fluid = job.waterCleared >= job.lavaCleared ? Blocks.WATER : Blocks.LAVA;
        int outer = summon.ringRadii.size() - 1;
        if (outer < 0) {
            return;
        }
        double radius = summon.ringRadii.get(outer);
        int slots = orbitSlotsFor(radius);
        int perSlot = cellsPerSlot(summon, outer);
        // 放在最外环"最上面一层方块之上 1 格"，不替换原有的环方块（取截面里最高的那一格）
        int[][] cells = stageCells(summon.ringStage.get(outer));
        int topCell = 0;
        for (int cell = 0; cell < perSlot; cell++) {
            if (cells[cell][1] > cells[topCell][1]) {
                topCell = cell;
            }
        }
        for (int slot = 0; slot < slots; slot++) {
            double[] top = orbitPosition(summon, data, outer, slot * perSlot + topCell);
            BlockPos target = BlockPos.containing(top[0], top[1] + 1.0D, top[2]);
            if (level.getBlockState(target).isAir()) {
                // 第 14 批修复：用 UPDATE_ALL + 调度流体 tick，让铺出的流体能真正流动
                level.setBlock(target, fluid.defaultBlockState(), 3);
                level.scheduleTick(target, fluid, 5);
                summon.job.protectedKeys.add(target.asLong());
            }
        }
        LOGGER.info("[divinebeast] {} 清除了 {} 格水 / {} 格岩浆 → 最外圈（半径 {}）方块上方铺满{}",
                level.dimension().location(), job.waterCleared, job.lavaCleared,
                (int) radius, fluid == Blocks.WATER ? "水" : "岩浆");
    }

    /**
     * 把场地范围内的<b>流体</b>（水 / 岩浆等）全部清成空气：
     * 覆盖台面以上已经清过的区域，以及台面以下 16 格（防止池子、含水层继续灌进来）。
     */
    /**
     * 建造结束后的<b>总清理</b>：以底座为底、向上一直到圆环最高点，
     * 半径 {@link #RADIUS} 内凡<b>不是本次建造出来</b>的方块全部清成空气
     * （场地 5 层、尖刺、边界墙、圆环方块、外圈流体这些都保留）。
     *
     * @return true = 整个圆柱都扫完了
     */
    private static boolean cleanupTick(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                       Summon summon) {
        Job job = summon.job;
        if (job.columnsX == null) {
            return true;
        }
        int top = Math.max(job.y0, summon.ringTopY);
        if (job.cleanCursor < 0) {
            job.cleanCursor = 0;
            job.cleanY = top;
        }
        int budget = CLEANUP_CHECKS_PER_TICK;
        while (budget > 0 && job.cleanCursor < job.columnsX.length) {
            int x = job.columnsX[job.cleanCursor];
            int z = job.columnsZ[job.cleanCursor];
            while (budget > 0 && job.cleanY >= job.y0) {
                BlockPos pos = new BlockPos(x, job.cleanY, z);
                if (!level.getBlockState(pos).isAir()) {
                    long key = pos.asLong();
                    if (!summon.ringKeys.contains(key) && !job.protectedKeys.contains(key)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                job.cleanY--;
                budget--;
            }
            if (job.cleanY < job.y0) {
                job.cleanCursor++;
                job.cleanY = top;
            }
        }
        return job.cleanCursor >= job.columnsX.length;
    }

    /**
     * 从法阵中心打出一道<b>倾斜光束</b>，终点就是被吸收的那块方块 ——
     * 所以光束不再垂直往下，而是带着倾斜角扎到目标上。
     */
    private static void emitBeam(ServerLevel level, BossArenaData data,
                                 double tx, double ty, double tz) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double cy = circleY(data);
        double dx = tx - cx;
        double dy = ty - cy;
        double dz = tz - cz;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-4D) {
            return;
        }
        int points = Math.min(BEAM_POINTS, Math.max(4, (int) (length / 2.0D)));
        for (int i = 0; i <= points; i++) {
            double t = i / (double) points;
            emitAt(level, ParticleTypes.END_ROD, cx + dx * t, cy + dy * t, cz + dz * t);
        }
        // 终点收束：粒子在这块方块的位置聚一下，随即方块被吸收、粒子散去
        emitAt(level, ParticleTypes.ELECTRIC_SPARK, tx, ty, tz);
    }

    /** 把"光束散掉后抵达圆环"的方块排进队列：每挖掉 1 块就排 {@link #ORBIT_MULTIPLIER} 块，错峰抵达。 */
    private static void queueRingBlocks(Summon summon, BlockState state) {
        BlockState safe = noGravityVariant(state);
        // 一丝不少：不设上限、不丢弃，全部排队等落环
        for (int copy = 0; copy < ORBIT_MULTIPLIER; copy++) {
            summon.pendingRing.add(new PendingRing(safe, summon.clock + RING_ARRIVE_DELAY + copy));
        }
    }

    /** 让到期（光束已散）的方块真正出现在圆环上；装不下就先加环 / 往外扩。 */
    private static void arriveRingBlocks(ServerLevel level, BossArenaData data, Summon summon,
                                         DivineBoss.Kind kind) {
        if (summon.pendingRing.isEmpty()) {
            return;
        }
        // 方块比现有环多 → 先往环中间插环，插满了再往外扩
        ensureRingCapacity(summon, summon.orbitCells.size() + summon.pendingRing.size());
        // 待落环的方块很多时提高吞吐，保证"被挖掉的方块全部落到环上"
        int budget = Math.min(6000,
                Math.max(RING_ARRIVE_PER_TICK, summon.pendingRing.size() / 100));
        while (budget > 0 && !summon.pendingRing.isEmpty()
                && summon.pendingRing.peekFirst().arriveTick() <= summon.clock) {
            PendingRing pending = summon.pendingRing.pollFirst();
            if (!spawnOrbiter(level, data, summon, kind, pending.state())) {
                // 放不下（环已到上限）：塞回队首，一块都不能丢
                summon.pendingRing.addFirst(pending);
                return;
            }
            budget--;
        }
    }

    /**
     * 把一个方块直接放进一个<b>随机</b>的、还有空位的圆环（真实方块，不用实体）。
     * <b>一丝不能少</b>：某格被占用（环交叠）就继续换下一格，直到真正放下去为止。
     */
    private static boolean spawnOrbiter(ServerLevel level, BossArenaData data, Summon summon,
                                        DivineBoss.Kind kind, BlockState state) {
        // 细环必须在末影水晶被打碎之后才开始建：没进仪式阶段就不允许放环方块
        if (data.phase() != PHASE_RITUAL) {
            return false;
        }
        for (int attempt = 0; attempt < 256; attempt++) {
            int ringCount = summon.ringRadii.size();
            if (ringCount <= 0) {
                return false;
            }
            if (summon.orbitCells.size() >= ORBIT_CAP) {
                return false;
            }
            // 从最内圈开始，把一个环填满后再填下一个：保证每个圆环都是完整的
            int ring = -1;
            for (int r = 0; r < ringCount; r++) {
                if (summon.ringUsed.get(r) < summon.ringSlots.get(r)) {
                    ring = r;
                    break;
                }
            }
            if (ring < 0) {
                return false;   // 现有环都满了：交给调用方先去"加环/外扩"
            }
            int used = summon.ringUsed.get(ring);
            summon.ringUsed.set(ring, used + 1);
            double[] pos = orbitPosition(summon, data, ring, used);
            BlockPos target = BlockPos.containing(pos[0], pos[1], pos[2]);
            if (!level.getBlockState(target).isAir()) {
                continue;   // 这一格被别的环/方块占了：换下一格，不能丢块
            }
            level.setBlock(target, state, 2);
            summon.orbitCells.add(target);
            summon.ringKeys.add(target.asLong());
            if (isUsable(kind, state.getBlock())) {
                summon.usableCells.add(target);
            }
            return true;
        }
        return false;
    }

    /** 初始化/重置环：恢复成 5 个初始环（25~100 均匀分布）。 */
    private static void resetRings(Summon summon) {
        summon.ringRadii.clear();
        summon.ringUsed.clear();
        summon.ringSlots.clear();
        summon.ringStage.clear();
        summon.ringPhase = 0;
        summon.fatInsertCursor = 0;
        summon.tubeStageCursor = 1;
        summon.tubeRingCursor = -1;
        double step = (ORBIT_MAX_RADIUS - ORBIT_MIN_RADIUS) / (ORBIT_INITIAL_RINGS - 1);
        for (int i = 0; i < ORBIT_INITIAL_RINGS; i++) {
            // 第一阶段：初始 5 个环全部用"一格方块"建成（管半径 0）
            insertRingAt(summon, i, ORBIT_MIN_RADIUS + i * step, 0);
        }
    }

    /** 在 index 处插入一个环（stage = 管半径阶段：0 细环 / 1~3 圆柱环）。 */
    private static void insertRingAt(Summon summon, int index, double radius, int stage) {
        summon.ringRadii.add(index, radius);
        summon.ringStage.add(index, stage);
        // 槽位 = 周长（一块一格）× 截面方块数
        summon.ringSlots.add(index, orbitSlotsFor(radius) * stageCells(stage).length);
        summon.ringUsed.add(index, 0);
    }

    /** 该半径圆环沿圆周的槽位数（一块一格，保证首尾相连）。 */
    private static int orbitSlotsFor(double radius) {
        return Math.max(12, (int) Math.round(Math.PI * 2.0D * radius));
    }

    /** 所有环的槽位总数。 */
    private static int totalRingSlots(Summon summon) {
        int total = 0;
        for (int slots : summon.ringSlots) {
            total += slots;
        }
        return total;
    }

    /**
     * 环的构建顺序（四阶段）：
     * <ol>
     *   <li><b>阶段 0</b>：先用"一格方块"把初始 5 个细环<b>全部建满</b>；</li>
     *   <li><b>阶段 1</b>：把这 5 个细环<b>由外向内</b>变成圆柱环（细环本身成为圆柱的圆心）；</li>
     *   <li><b>阶段 2</b>：还不够，<b>由外向内</b>在两环之间插新的圆柱环；</li>
     *   <li><b>阶段 3</b>：再不够，做"不均匀"的通用构建（中间插环 / 往外扩）。</li>
     * </ol>
     */
    private static void ensureRingCapacity(Summon summon, int needed) {
        if (totalRingSlots(summon) >= needed) {
            return;
        }
        // 阶段 0：初始 5 个细环填满前，不加任何新环、也不变粗
        if (summon.ringPhase == 0) {
            summon.ringPhase = 1;
            summon.fatInsertCursor = 0;
        }
        // 阶段 1：由外向内、分几次把初始 5 个细环的管半径 1 → 2 → 3 逐渐加粗
        if (summon.ringPhase == 1) {
            int guard = 0;
            while (totalRingSlots(summon) < needed && guard++ < 64) {
                if (!advanceTubeThickness(summon)) {
                    summon.ringPhase = 2;
                    summon.fatInsertCursor = 0;
                    break;
                }
            }
            if (totalRingSlots(summon) >= needed) {
                return;
            }
        }
        // 阶段 2：由外向内，在相邻环之间插入新的 3 格半径圆柱环
        if (summon.ringPhase == 2) {
            int guard = 0;
            while (totalRingSlots(summon) < needed && guard++ < RING_SAFETY_MAX_RINGS) {
                if (!insertFatRingOuterToInner(summon)) {
                    summon.ringPhase = 3;
                    break;
                }
            }
            if (totalRingSlots(summon) >= needed) {
                return;
            }
        }
        // 阶段 3：不均匀构建（先中间插环，插不下再往外扩）
        int guard = 0;
        while (totalRingSlots(summon) < needed
                && summon.ringRadii.size() < RING_SAFETY_MAX_RINGS && guard++ < 4096) {
            if (!insertMidRing(summon)) {
                extendOutwardRing(summon);
            }
        }
    }

    /**
     * 阶段 1 的一步：由外向内，把管半径 1 → 2 → 3 分几次加粗。
     * <ol>
     *   <li>第一遍：最外环 → 最内环，全部加粗到半径 1；</li>
     *   <li>第二遍：同样由外向内，全部加粗到半径 2；</li>
     *   <li>第三遍：由外向内，全部加粗到半径 3（最终圆柱环）。</li>
     * </ol>
     * 每加粗一层，原有方块正好落在新的管截面里，只会补上新增的外壳方块，不会挪动旧方块。
     *
     * @return false = 已经加粗到半径 3，阶段 1 结束
     */
    private static boolean advanceTubeThickness(Summon summon) {
        int n = summon.ringRadii.size();
        if (summon.tubeStageCursor > 3) {
            return false;
        }
        if (summon.tubeRingCursor < 0 || summon.tubeRingCursor >= n) {
            summon.tubeRingCursor = n - 1;   // 从最外环开始
        }
        int ring = summon.tubeRingCursor;
        int stage = summon.tubeStageCursor;
        if (summon.ringStage.get(ring) < stage) {
            increaseRingStage(summon, ring, stage);
        }
        summon.tubeRingCursor--;
        if (summon.tubeRingCursor < 0) {
            summon.tubeStageCursor++;          // 下一遍：所有环再粗一层
            summon.tubeRingCursor = n - 1;
        }
        return summon.tubeStageCursor <= 3;
    }

    /**
     * 把第 ring 个环的管半径提高到 stage：容量扩成"周长 × 该半径的截面方块数"，
     * 已放的方块仍落在新截面内，重新计数后会自动只补新增外壳的格子。
     */
    private static void increaseRingStage(Summon summon, int ring, int stage) {
        if (ring < 0 || ring >= summon.ringRadii.size()) {
            return;
        }
        if (summon.ringStage.get(ring) >= stage) {
            return;
        }
        summon.ringStage.set(ring, stage);
        summon.ringSlots.set(ring,
                orbitSlotsFor(summon.ringRadii.get(ring)) * stageCells(stage).length);
        summon.ringUsed.set(ring, 0);
    }

    /** 阶段 1：从最外一对环开始往内，在每两个环中间插一个 3 格半径的圆柱环。 */
    private static boolean insertFatRingOuterToInner(Summon summon) {
        int n = summon.ringRadii.size();
        for (int g = summon.fatInsertCursor; g < n - 1; g++) {
            int i = n - 2 - g;   // 0 = 最外一对
            double a = summon.ringRadii.get(i);
            double b = summon.ringRadii.get(i + 1);
            if (b - a < RING_MIN_GAP * 2.0D) {
                continue;
            }
            insertRingAt(summon, i + 1, (a + b) / 2.0D, 3);
            summon.fatInsertCursor = g + 1;
            return true;
        }
        return false;
    }

    /** 阶段 2：在"每两个环中间"插一个圆柱环，从最内层的一对开始。 */
    private static boolean insertMidRing(Summon summon) {
        for (int i = 0; i + 1 < summon.ringRadii.size(); i++) {
            double a = summon.ringRadii.get(i);
            double b = summon.ringRadii.get(i + 1);
            if (b - a < RING_MIN_GAP * 2.0D) {
                continue;   // 间距小于 18 就插不下（插进去两边都不足 9 格）
            }
            insertRingAt(summon, i + 1, (a + b) / 2.0D, 3);
            return true;
        }
        return false;
    }

    /** 阶段 2：环中间都插满了还不够：最外环继续往外扩（间距至少 9 格）。 */
    private static void extendOutwardRing(Summon summon) {
        int n = summon.ringRadii.size();
        double last = summon.ringRadii.get(n - 1);
        double gap = n >= 2 ? Math.max(RING_MIN_GAP, last - summon.ringRadii.get(n - 2))
                : RING_MIN_GAP * 2.0D;
        if (last + gap > RING_SAFETY_MAX_RADIUS) {
            gap = RING_MIN_GAP;
        }
        insertRingAt(summon, n, last + gap, 3);
    }

    /** 该环每个圆周格子对应多少块方块（细环 1 块 / 圆柱环 29 块）。 */
    /** 该环每个圆周格子对应多少块方块（细环 1 块 / 圆柱环按各自管半径）。 */
    private static int cellsPerSlot(Summon summon, int ring) {
        return stageCells(summon.ringStage.get(ring)).length;
    }

    /**
     * 圆环上某个方块的最终位置：细环就是一格，圆柱环则在半径 3 的管状截面内分布。
     */
    /** 圆环上一个方块的最终位置：所有环都在同一水平面上，只靠半径区分；高度夹在高度限制内。 */
    private static double[] orbitPosition(Summon summon, BossArenaData data, int ring, int cellIndex) {
        double radius = summon.ringRadii.get(ring);
        int slots = orbitSlotsFor(radius);
        int perSlot = cellsPerSlot(summon, ring);
        int slot = cellIndex / perSlot;
        int[] tube = stageCells(summon.ringStage.get(ring))[cellIndex % perSlot];
        double theta = (slot + 0.5D) / slots * Math.PI * 2.0D;
        long radiusKey = (long) Math.round(radius);
        long seed = arenaSeed(data);
        // 以"最内圈圆环的中轴平面"为基准：每个环的中轴高度在 ±10 格内浮动
        // （全部用半径做散列，这样中途插入新环也不会改变已有环的位置）
        int offsetHash = (int) Math.floorMod(seed ^ (radiusKey * 2654435761L) ^ 0x9E3779B97F4A7C15L, 21L);
        double baseY = orbitCenterY(data) + (offsetHash - 10);
        double arena = Double.isNaN(data.arenaY()) ? 64.0D : data.arenaY();
        baseY = Math.max(arena + 8.0D, baseY);
        // 每个圆环的倾斜角度都不同（同样按半径散列），并夹到"最高点不超过建筑高度限制"
        double tiltRandom = Math.floorMod(seed * 31L ^ (radiusKey * 40503L) ^ 0x632BE59BD9B4E019L, 1000L)
                / 1000.0D;
        double tilt = Math.toRadians(ORBIT_MAX_TILT * tiltRandom);
        double roomAbove = summon.ringTopY - baseY - RING_TUBE_RADIUS - 1.0D;
        if (roomAbove <= 0.0D) {
            tilt = 0.0D;   // 高度不够就放平，绝不越过高度限制
        } else {
            double sinLimit = Math.min(1.0D, roomAbove / Math.max(1.0D, radius));
            if (Math.sin(tilt) > sinLimit) {
                tilt = Math.asin(sinLimit);
            }
        }
        double yaw = Math.toRadians(Math.floorMod(seed + radiusKey * 77L, 360L));
        double tubeRadius = radius + tube[0];
        // 先绕 X 轴倾斜，再绕 Y 轴转向
        double px = Math.cos(theta) * tubeRadius;
        double py = -Math.sin(theta) * tubeRadius * Math.sin(tilt);
        double pz = Math.sin(theta) * tubeRadius * Math.cos(tilt);
        double rx = px * Math.cos(yaw) + pz * Math.sin(yaw);
        double rz = -px * Math.sin(yaw) + pz * Math.cos(yaw);
        return new double[]{
                data.siteX() + 0.5D + rx,
                baseY + py + tube[1],
                data.siteZ() + 0.5D + rz};
    }

    /** 尖刺用的混合材质（保持"多种方块拼爪子"）：三套场地各不相同 */
    private static final Block[] SELF_SPIKE = {
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
            Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_DIORITE, Blocks.POLISHED_ANDESITE,
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES,
            Blocks.POLISHED_DEEPSLATE
    };
    private static final Block[] BEAST_SPIKE = {
            Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS,
            Blocks.RED_NETHER_BRICKS, Blocks.QUARTZ_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK,
            Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ
    };
    /** 末地地面用：末地原有的末地石 / 末地石砖 + 黑曜石（同心圆装饰保留） */
    private static final Block[] HE_SPIKE = {
            Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.OBSIDIAN
    };

    private static Block[] spikePaletteFor(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> SELF_SPIKE;
            case BEAST -> BEAST_SPIKE;
            case HE -> HE_SPIKE;
        };
    }

    /** 尖刺方块：从混合材质里按坐标哈希随机取，保证一根爪子上有多种材质。 */
    private static BlockState pickSpikeBlock(DivineBoss.Kind kind, long seed, int x, int y, int z) {
        Block[] palette = spikePaletteFor(kind);
        long hash = seed ^ (x * 73856093L) ^ (y * 83492791L) ^ (z * 19349663L);
        return palette[(int) Math.floorMod(hash, (long) palette.length)].defaultBlockState();
    }

    /** 末地：水晶打碎前预先建造 5 个半径 3 圆柱环的任务。 */
    private static final class EndRingPrebuild {
        final Summon summon = new Summon();
        int ring;
        int cell;

        EndRingPrebuild() {
            resetRings(summon);
            for (int i = 0; i < summon.ringRadii.size(); i++) {
                increaseRingStage(summon, i, 3);
            }
        }
    }

    /** 预建推进：每 tick 最多放 3000 块，由内向外把 5 个圆柱环建满（三个维度通用）。 */
    private static void advanceEndRingPrebuild(ServerLevel level, BossArenaData data,
                                               DivineBoss.Kind kind) {
        EndRingPrebuild job = END_PREBUILDS.get(level.dimension());
        if (job == null) {
            return;
        }
        int budget = 512;
        while (budget > 0 && job.ring < job.summon.ringRadii.size()) {
            int capacity = job.summon.ringSlots.get(job.ring);
            while (budget > 0 && job.cell < capacity) {
                double[] pos = orbitPosition(job.summon, data, job.ring, job.cell);
                BlockPos target = BlockPos.containing(pos[0], pos[1], pos[2]);
                // 区块还没加载：本 tick 先不继续（不消耗预算），等区块加载后再建，
                // 避免预建过程强制加载大量区块造成传送后卡死
                if (!level.hasChunk(Math.floorDiv(target.getX(), 16),
                        Math.floorDiv(target.getZ(), 16))) {
                    return;
                }
                if (level.getBlockState(target).isAir()) {
                    level.setBlock(target,
                            prebuildRingBlock(kind, target, job.ring, job.cell), 2);
                }
                job.cell++;
                budget--;
            }
            if (job.cell >= capacity) {
                job.ring++;
                job.cell = 0;
            }
        }
        if (job.ring >= job.summon.ringRadii.size()) {
            END_PREBUILDS.remove(level.dimension());
            END_PREBUILT_READY.add(level.dimension());
            broadcast(level, Component.translatable("divinebeast.msg.rings_ready"));
            LOGGER.info("[divinebeast] {} 圆环已建好（5 个圆柱环），开始场地改造",
                    level.dimension().location());
        }
    }

    /** 预建圆环的方块：按维度从"本世界方块"里按坐标哈希随机取（树叶设为持久不掉落）。 */
    private static BlockState prebuildRingBlock(DivineBoss.Kind kind, BlockPos pos,
                                                int ring, int cell) {
        Block[] palette = ringPaletteFor(kind);
        long hash = pos.asLong() * 341873128712L
                ^ ring * 132897987541L ^ cell * 2654435761L;
        int index = (int) Math.floorMod(hash, (long) palette.length);
        BlockState state = palette[index].defaultBlockState();
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT)) {
            state = state.setValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT, true);
        }
        return state;
    }

    /** 把水晶打碎前建好的 5 个圆柱环登记为仪式的初始圆环（已满、不可再填）。 */
    private static void adoptEndRings(BossArenaData data, Summon summon, DivineBoss.Kind kind) {
        Block[] palette = ringPaletteFor(kind);
        for (int ring = 0; ring < summon.ringRadii.size(); ring++) {
            increaseRingStage(summon, ring, 3);
            int capacity = summon.ringSlots.get(ring);
            summon.ringUsed.set(ring, capacity);
            for (int cell = 0; cell < capacity; cell++) {
                double[] pos = orbitPosition(summon, data, ring, cell);
                BlockPos target = BlockPos.containing(pos[0], pos[1], pos[2]);
                summon.orbitCells.add(target);
                summon.ringKeys.add(target.asLong());
                BlockState state = palette[(int) Math.floorMod(
                        target.asLong() ^ (ring * 31L) ^ cell, (long) palette.length)]
                        .defaultBlockState();
                if (isUsable(kind, state.getBlock())) {
                    summon.usableCells.add(target);
                }
            }
        }
    }

    /** 把有重力的方块换成没有重力的相似方块（沙子 → 砂岩、砂砾 → 圆石…）。 */
    private static BlockState noGravityVariant(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.SAND) {
            return Blocks.SANDSTONE.defaultBlockState();
        }
        if (block == Blocks.RED_SAND) {
            return Blocks.RED_SANDSTONE.defaultBlockState();
        }
        if (block == Blocks.GRAVEL) {
            return Blocks.COBBLESTONE.defaultBlockState();
        }
        if (block == Blocks.ANVIL || block == Blocks.CHIPPED_ANVIL || block == Blocks.DAMAGED_ANVIL) {
            return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return state;
    }

    /** 悬浮方块圆环的中心高度：取法阵与场地的正中间。 */
    private static double orbitCenterY(BossArenaData data) {
        double circle = circleY(data);
        double arena = Double.isNaN(data.arenaY()) ? 64.0D : data.arenaY();
        return (circle + arena) / 2.0D;
    }

    /** 在圆环中心（法阵与场地正中间）放置一颗末影水晶。 */
    private static void spawnRingCrystal(ServerLevel level, BossArenaData data) {
        double x = data.siteX() + 0.5D;
        double y = orbitCenterY(data);
        double z = data.siteZ() + 0.5D;
        if (Double.isNaN(y)) {
            return;
        }
        net.minecraft.world.entity.boss.enderdragon.EndCrystal crystal =
                new net.minecraft.world.entity.boss.enderdragon.EndCrystal(level, x, y, z);
        crystal.setShowBottom(false);
        level.addFreshEntity(crystal);
        LOGGER.info("[divinebeast] {} 圆环中心已放置末影水晶（{}, {}, {}）",
                level.dimension().location(), (int) x, (int) y, (int) z);
    }

    /** 圆环中心的水晶每 2 秒（40 tick）检测一次，被破坏/消失就立刻重新放回去。 */
    private static void tickRingCrystal(ServerLevel level, BossArenaData data) {
        if (level.getGameTime() % 40L != 0L) {
            return;
        }
        double x = data.siteX() + 0.5D;
        double y = orbitCenterY(data);
        double z = data.siteZ() + 0.5D;
        if (Double.isNaN(y)) {
            return;
        }
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                x - 3.0D, y - 3.0D, z - 3.0D, x + 3.0D, y + 3.0D, z + 3.0D);
        if (!level.getEntitiesOfClass(
                net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, box).isEmpty()) {
            return;
        }
        spawnRingCrystal(level, data);
    }

    /**
     * 浇注一 tick：台面按"由中心向外"铺开；每一列优先消耗空中圆环里<b>能用来做场地的方块</b>
     * （调色板里的完整方块），不够就用调色板随机补一块（等效于"合成"）。
     *
     * @return true = 台面已经铺完
     */
    private static boolean pourTick(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                    Summon summon) {
        Job job = summon.job;
        if (job.cursor >= job.columnsX.length) {
            return true;
        }
        // 第 19 批：浇注阶段不再反复重扫流体——
        // 流体已在吸收阶段"同一列里和固体一起清完"，这里直接铺台面即可
        int budget = POUR_COLUMNS_PER_TICK;
        while (budget-- > 0 && job.cursor < job.columnsX.length) {
            int x = job.columnsX[job.cursor];
            int z = job.columnsZ[job.cursor];
            job.cursor++;
            // 第 19 批修正：铺台面前先清掉这一列的流体（水/岩浆），
            // 否则建造期间液体会一直流动，占用大量 tick 计算 → 卡
            for (int fy = job.y0 + 8; fy >= job.y0 - 32; fy--) {
                BlockPos fluidPos = new BlockPos(x, fy, z);
                BlockState fluidState = level.getBlockState(fluidPos);
                if (!fluidState.getFluidState().isEmpty()) {
                    level.setBlock(fluidPos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // 点缀用的同心圆优先（不同材质），其余用底座材质
            BlockState decor = decorBlock(kind, job.seed, job.centerX, job.centerZ, x, z);
            BlockState state = decor != null ? decor
                    : takeOrbiterBlock(level, kind, summon, job.seed, x, job.y0, z);
            // 场地厚度 5：同一列往下铺 5 层
            for (int layer = 0; layer < FLOOR_DEPTH; layer++) {
                BlockPos pos = new BlockPos(x, job.y0 - layer, z);
                level.setBlock(pos, state, 2);
                job.protectedKeys.add(pos.asLong());
            }
            emitAt(level, new BlockParticleOption(ParticleTypes.BLOCK, state),
                    x + 0.5D, job.y0 + 1.2D, z + 0.5D);
        }
        return job.cursor >= job.columnsX.length;
    }

    /**
     * 第 19 批：结束后单独扫一遍全场地流体（保留该步骤）。
     *
     * <p>建造期间已经以"每列清流体 + 吸收时同列清流体"避免液体持续流动；
     * 这一遍是收尾：半径内从台面以上 8 格到台面以下 32 格，把所有水 / 岩浆清成空气。
     * 分批推进，整个 range 扫完返回 true（由 {@code STAGE_CLEANUP} 等待）。
     */
    private static boolean sweepFluids(ServerLevel level, Job job) {
        if (job.columnsX == null) {
            return true;
        }
        if (job.fluidCursor < 0) {
            job.fluidCursor = 0;
        }
        int bottom = job.y0 - 32;
        int top = job.y0 + 8;
        int budget = FLUID_COLUMNS_PER_TICK;
        while (budget-- > 0 && job.fluidCursor < job.columnsX.length) {
            int x = job.columnsX[job.fluidCursor];
            int z = job.columnsZ[job.fluidCursor];
            job.fluidCursor++;
            for (int y = top; y >= bottom; y--) {
                BlockPos p = new BlockPos(x, y, z);
                BlockState fluid = level.getBlockState(p);
                if (!fluid.getFluidState().isEmpty()) {
                    if (fluid.is(Blocks.WATER)) {
                        job.waterCleared++;
                    } else if (fluid.is(Blocks.LAVA)) {
                        job.lavaCleared++;
                    }
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        return job.fluidCursor >= job.columnsX.length;
    }

    /**
     * 从空中圆环取一块"能用来做场地"的方块：直接把那个真实方块变成空气，
     * 然后拿它的方块状态去铺地（于是圆环被一块块"拆下来"变成场地）；
     * 环里没有可用方块时就用调色板随机补一块。
     */
    private static BlockState takeOrbiterBlock(ServerLevel level, DivineBoss.Kind kind,
                                               Summon summon, long seed, int x, int y, int z) {
        while (!summon.usableCells.isEmpty()) {
            BlockPos pos = summon.usableCells.poll();
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            summon.orbitCells.remove(pos);
            summon.ringKeys.remove(pos.asLong());
            return state;
        }
        return pickSpikeBlock(kind, seed, x, y, z);
    }

    /**
     * 这块方块能不能用来做场地：调色板里的"直接可用"，
     * 基材（石头 → 石砖、深板岩 → 深板岩砖、下界岩 → 下界砖、末地石 → 末地石砖……）算"有合成路径"。
     */
    private static boolean isUsable(DivineBoss.Kind kind, Block block) {
        for (Block candidate : paletteFor(kind)) {
            if (candidate == block) {
                return true;
            }
        }
        for (Block candidate : sourcesFor(kind)) {
            if (candidate == block) {
                return true;
            }
        }
        return false;
    }

    /** 各体系"能合成成场地材料"的基材。 */
    private static Block[] sourcesFor(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> SELF_SOURCES;
            case BEAST -> BEAST_SOURCES;
            case HE -> HE_SOURCES;
        };
    }

    /** 收掉所有圆环方块（异常兜底用；正常结束时多余的方块会留在空中）。 */
    private static void discardOrbiters(ServerLevel level, BossArenaData data, Summon summon) {
        for (BlockPos pos : new ArrayList<>(summon.orbitCells)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        summon.orbitCells.clear();
        summon.ringKeys.clear();
        summon.usableCells.clear();
        summon.pendingRing.clear();
        resetRings(summon);
    }

    /** 尖刺 + 边界墙 + 召唤 boss（在光柱阶段完成）。 */
    private static void advanceSpikes(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                      Summon summon) {
        if (summon.bossSpawned) {
            return;
        }
        Job job = summon.job;
        if (job.spikes == null) {
            job.spikes = spikes(data);
            LOGGER.info("[divinebeast] {} 竞技场尖刺 {} 块（{}~{} 根向内倾斜的爪子，根部 ≥{} 格）",
                    level.dimension().location(), job.spikes.size(), SPIKE_MIN_COUNT, SPIKE_MAX_COUNT,
                    (int) SPIKE_INNER_RADIUS);
        }
        if (job.spikeIndex < job.spikes.size()) {
            int budget = SPIKE_BLOCKS_PER_TICK;
            while (budget > 0 && job.spikeIndex < job.spikes.size()) {
                SpikeBlock block = job.spikes.get(job.spikeIndex++);
                int x = block.x();
                int y = job.y0 + block.y();
                int z = block.z();
                level.setBlock(new BlockPos(x, y, z), pickBlock(kind, job.seed, x, y, z), 2);
                job.protectedKeys.add(new BlockPos(x, y, z).asLong());
                budget--;
            }
            return;
        }
        if (!job.wallDone) {
            buildWall(level, job, kind);
            job.wallDone = true;
        }
        spawnBoss(level, kind, data, job);
        summon.bossSpawned = true;
    }

    /** 在半径 {@link #RADIUS} 格的边缘立一圈 1 格高的随机砖矮墙。 */
    private static void buildWall(ServerLevel level, Job job, DivineBoss.Kind kind) {
        int y = job.y0 + 1;
        for (double deg = 0.0D; deg < 360.0D; deg += 0.25D) {
            double rad = Math.toRadians(deg);
            int x = job.centerX + (int) Math.round(Math.cos(rad) * RADIUS);
            int z = job.centerZ + (int) Math.round(Math.sin(rad) * RADIUS);
            level.setBlock(new BlockPos(x, y, z), pickBlock(kind, job.seed, x, y, z), 2);
            level.setBlock(new BlockPos(x, job.y0, z), pickBlock(kind, job.seed, x, job.y0, z), 2);
            job.protectedKeys.add(new BlockPos(x, y, z).asLong());
            job.protectedKeys.add(new BlockPos(x, job.y0, z).asLong());
        }
    }

    /** 预计算圆盘内的所有列，并按"离圆心由近到远"排序（浇注时从中心向外长）。 */
    private static void buildColumns(Job job) {
        int size = RADIUS * 2 + 1;
        int[] xs = new int[size * size];
        int[] zs = new int[size * size];
        int count = 0;
        int radiusSq = RADIUS * RADIUS;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > radiusSq) {
                    continue;
                }
                xs[count] = job.centerX + dx;
                zs[count] = job.centerZ + dz;
                count++;
            }
        }
        // 用 "距离² * 131072 + 下标" 打包成 long 排序：距离近的排前面
        long[] keys = new long[count];
        for (int i = 0; i < count; i++) {
            int dx = xs[i] - job.centerX;
            int dz = zs[i] - job.centerZ;
            keys[i] = (long) (dx * dx + dz * dz) * 131072L + i;
        }
        java.util.Arrays.sort(keys);
        int[] sortedX = new int[count];
        int[] sortedZ = new int[count];
        for (int i = 0; i < count; i++) {
            int index = (int) (keys[i] % 131072L);
            sortedX[i] = xs[index];
            sortedZ[i] = zs[index];
        }
        job.columnsX = sortedX;
        job.columnsZ = sortedZ;
    }

    // ==================================================================
    // 粒子表现
    // ==================================================================

    /**
     * 法阵高度：就悬在末影水晶那个高度（非地狱 ≈ 300 格），远高于地面竞技场
     * （场地至少比法阵低 100 格以上）。
     */
    private static double circleY(BossArenaData data) {
        if (!Double.isNaN(data.crystalY())) {
            return data.crystalY() - 0.6D;
        }
        if (!Double.isNaN(data.arenaY())) {
            return data.arenaY() - 0.6D;
        }
        return 64.0D;
    }

    /**
     * 法阵的一层：{@code radius} 是相对场地半径的比例；
     * {@code sides <= 2} 表示"圆"，否则是正多边形（六边形 / 三角形 / 四边形 / 五边形 / 八边形 / 十二边形…）。
     * {@code speed} 为角速度（正 = 顺向，负 = 逆向），{@code phase} 是初始相位。
     */
    private record Ring(double radius, int sides, double speed, double phase, ParticleOptions particle) {
    }

    /** 「我」的法阵：多重圆 + 十二/六/四/八/十/十六边 + 径向辐条 + 三角（全部停止旋转） */
    private static final List<Ring> RINGS_SELF = List.of(
            new Ring(1.00D, 0, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.97D, 0, 0.0D, 0.4D, ParticleTypes.ENCHANT),
            new Ring(0.90D, 12, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.82D, 6, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.74D, 4, 0.0D, Math.PI / 4.0D, ParticleTypes.END_ROD),
            new Ring(0.66D, -16, 0.0D, 0.0D, ParticleTypes.ELECTRIC_SPARK),
            new Ring(0.58D, 8, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.50D, 3, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.42D, 10, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.34D, 0, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.26D, 16, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.18D, 6, 0.0D, 0.0D, ParticleTypes.END_ROD)
    );
    /** 「兽」的法阵：烈焰 + 灵魂火 + 三重三角 + 六/五/八/九边 + 辐条（全部停止旋转） */
    private static final List<Ring> RINGS_BEAST = List.of(
            new Ring(1.00D, 0, 0.0D, 0.0D, ParticleTypes.SOUL_FIRE_FLAME),
            new Ring(0.95D, 0, 0.0D, 0.5D, ParticleTypes.FLAME),
            new Ring(0.88D, 3, 0.0D, 0.0D, ParticleTypes.SOUL_FIRE_FLAME),
            new Ring(0.88D, 3, 0.0D, Math.PI, ParticleTypes.FLAME),
            new Ring(0.78D, -12, 0.0D, 0.0D, ParticleTypes.ELECTRIC_SPARK),
            new Ring(0.68D, 6, 0.0D, 0.0D, ParticleTypes.SOUL_FIRE_FLAME),
            new Ring(0.58D, 5, 0.0D, 0.0D, ParticleTypes.FLAME),
            new Ring(0.48D, 8, 0.0D, 0.0D, ParticleTypes.SOUL_FIRE_FLAME),
            new Ring(0.38D, 0, 0.0D, 0.0D, ParticleTypes.FLAME),
            new Ring(0.28D, 9, 0.0D, 0.0D, ParticleTypes.SOUL_FIRE_FLAME),
            new Ring(0.18D, 0, 0.0D, 0.0D, ParticleTypes.ELECTRIC_SPARK)
    );
    /** 「祂」的法阵：末地白光 + 紫 enchant + 十六/十二/八/十/九/六/四边 + 辐条（全部停止旋转） */
    private static final List<Ring> RINGS_HE = List.of(
            new Ring(1.00D, 0, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.96D, 16, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.90D, 0, 0.0D, 0.3D, ParticleTypes.END_ROD),
            new Ring(0.84D, 12, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.76D, 8, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.68D, -20, 0.0D, 0.0D, ParticleTypes.ELECTRIC_SPARK),
            new Ring(0.60D, 5, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.52D, 10, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.44D, 6, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.36D, 9, 0.0D, 0.0D, ParticleTypes.END_ROD),
            new Ring(0.28D, 0, 0.0D, 0.0D, ParticleTypes.ENCHANT),
            new Ring(0.18D, 4, 0.0D, Math.PI / 4.0D, ParticleTypes.END_ROD)
    );

    /** 三个 boss 的法阵形状各不相同。 */
    private static List<Ring> ringsFor(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> RINGS_SELF;
            case BEAST -> RINGS_BEAST;
            case HE -> RINGS_HE;
        };
    }

    /** 同一条线上相邻粒子的目标间距：要求极密（远小于粒子半径） */
    private static final double PARTICLE_LINE_STEP = 0.01D;
    /** 单个形状每 tick 最多画多少个点（0.01 间距点数会爆炸，必须封顶才不卡服） */
    private static final int MAX_LINE_POINTS = 192;

    /** 按目标间距算点数：优先满足密间距，超过每 tick 上限就封顶。 */
    private static int linePointCount(double length) {
        long ideal = Math.round(length / PARTICLE_LINE_STEP);
        return (int) Math.min(MAX_LINE_POINTS, Math.max(8L, ideal));
    }

    /**
     * 法阵：按 boss 种类画不同形状（圆 / 多边形 / 径向辐条），且<b>停止旋转</b>。
     * 每 tick 只描 1/3 的环，每环按极密间距铺粒子，叠加后看起来是连续发光的复杂法阵。
     */
    private static void emitCircle(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                   int tick) {
        // 法阵已改为客户端自绘发光线条（CircleRenderer），不再发粒子包
    }

    /** 旧的粒子法阵绘制（保留以便回退，当前不调用）。 */
    private static void emitParticleCircleUnused(ServerLevel level, DivineBoss.Kind kind,
                                                 BossArenaData data, int tick) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double cy = circleY(data);
        List<Ring> rings = ringsFor(kind);
        for (int index = 0; index < rings.size(); index++) {
            if (index % 3 != tick % 3) {
                continue;   // 本 tick 只描这一组环
            }
            Ring ring = rings.get(index);
            double radius = RADIUS * ring.radius();
            double rotation = ring.phase();   // 不旋转
            if (ring.sides() < 0) {
                emitSpokePoints(level, cx, cy, cz, radius, -ring.sides(), rotation, ring.particle());
            } else if (ring.sides() <= 2) {
                emitCirclePoints(level, cx, cy, cz, radius,
                        linePointCount(Math.PI * 2.0D * radius), rotation, ring.particle());
            } else {
                double perimeter = 2.0D * ring.sides() * radius * Math.sin(Math.PI / ring.sides());
                int edgePoints = Math.max(4, linePointCount(perimeter) / ring.sides());
                emitPolygonPoints(level, cx, cy, cz, radius, ring.sides(), edgePoints,
                        rotation, ring.particle());
            }
        }
    }

    /** 一个圆：均匀取点。 */
    private static void emitCirclePoints(ServerLevel level, double cx, double cy, double cz,
                                         double radius, int points, double rotation,
                                         ParticleOptions particle) {
        for (int i = 0; i < points; i++) {
            double angle = rotation + (i / (double) points) * Math.PI * 2.0D;
            emitAt(level, particle, cx + Math.cos(angle) * radius, cy, cz + Math.sin(angle) * radius);
        }
    }

    /** 一个正多边形：沿每条边均匀取点。 */
    private static void emitPolygonPoints(ServerLevel level, double cx, double cy, double cz,
                                          double radius, int sides, int edgePoints,
                                          double rotation, ParticleOptions particle) {
        for (int side = 0; side < sides; side++) {
            double a0 = rotation + side * Math.PI * 2.0D / sides;
            double a1 = rotation + (side + 1) * Math.PI * 2.0D / sides;
            double x0 = cx + Math.cos(a0) * radius;
            double z0 = cz + Math.sin(a0) * radius;
            double x1 = cx + Math.cos(a1) * radius;
            double z1 = cz + Math.sin(a1) * radius;
            for (int i = 0; i < edgePoints; i++) {
                double t = i / (double) edgePoints;
                emitAt(level, particle, x0 + (x1 - x0) * t, cy, z0 + (z1 - z0) * t);
            }
        }
    }

    /** 径向辐条：从内圈（18% 半径）向外的直线，让法阵更复杂繁华。 */
    private static void emitSpokePoints(ServerLevel level, double cx, double cy, double cz,
                                        double radius, int count, double rotation,
                                        ParticleOptions particle) {
        for (int i = 0; i < count; i++) {
            double angle = rotation + i * Math.PI * 2.0D / count;
            double x0 = cx + Math.cos(angle) * radius * 0.18D;
            double z0 = cz + Math.sin(angle) * radius * 0.18D;
            double x1 = cx + Math.cos(angle) * radius;
            double z1 = cz + Math.sin(angle) * radius;
            int points = linePointCount(Math.hypot(x1 - x0, z1 - z0));
            for (int p = 0; p <= points; p++) {
                double t = p / (double) points;
                emitAt(level, particle, x0 + (x1 - x0) * t, cy, z0 + (z1 - z0) * t);
            }
        }
    }

    /**
     * 法阵消散：粒子一边继续画线，一边<b>向 boss 旋转汇聚</b>（不再收向圆心）。
     * 用 {@code progress} 把每个粒子从"环上的位置"插值到 boss 身上，并叠加一个旋转角。
     */
    private static void emitFadingCircle(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                         int tick) {
        // 消散效果也交给客户端自绘线条淡出（CircleRenderer 收到 active=false 后自动淡出）
    }

    /** 旧的粒子消散绘制（保留以便回退，当前不调用）。 */
    private static void emitParticleFadeUnused(ServerLevel level, DivineBoss.Kind kind,
                                               BossArenaData data, int tick) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double cy = circleY(data);
        double[] boss = bossCenter(level, data);
        double bx = boss == null ? cx : boss[0];
        double by = boss == null ? cy : boss[1] + 1.0D;
        double bz = boss == null ? cz : boss[2];
        double progress = Math.min(1.0D, tick / (double) FADE_TICKS);
        List<Ring> rings = ringsFor(kind);
        for (int index = 0; index < rings.size(); index++) {
            Ring ring = rings.get(index);
            double radius = RADIUS * ring.radius();
            double rotation = ring.phase() + progress * Math.PI * 2.0D;   // 边转边收
            if (ring.sides() < 0) {
                int count = -ring.sides();
                for (int i = 0; i < count; i++) {
                    double angle = rotation + i * Math.PI * 2.0D / count;
                    double x0 = cx + Math.cos(angle) * radius * 0.18D;
                    double z0 = cz + Math.sin(angle) * radius * 0.18D;
                    double x1 = cx + Math.cos(angle) * radius;
                    double z1 = cz + Math.sin(angle) * radius;
                    int points = linePointCount(Math.hypot(x1 - x0, z1 - z0));
                    for (int p = 0; p <= points; p++) {
                        double t = p / (double) points;
                        double x = x0 + (x1 - x0) * t;
                        double z = z0 + (z1 - z0) * t;
                        emitAt(level, ring.particle(),
                                x + (bx - x) * progress,
                                cy + (by - cy) * progress,
                                z + (bz - z) * progress);
                    }
                }
            } else if (ring.sides() <= 2) {
                int points = linePointCount(Math.PI * 2.0D * radius);
                for (int i = 0; i < points; i++) {
                    double angle = rotation + (i / (double) points) * Math.PI * 2.0D;
                    double x = cx + Math.cos(angle) * radius;
                    double z = cz + Math.sin(angle) * radius;
                    emitAt(level, ring.particle(),
                            x + (bx - x) * progress,
                            cy + (by - cy) * progress,
                            z + (bz - z) * progress);
                }
            } else {
                double perimeter = 2.0D * ring.sides() * radius * Math.sin(Math.PI / ring.sides());
                int edgePoints = Math.max(4, linePointCount(perimeter) / ring.sides());
                for (int side = 0; side < ring.sides(); side++) {
                    double a0 = rotation + side * Math.PI * 2.0D / ring.sides();
                    double a1 = rotation + (side + 1) * Math.PI * 2.0D / ring.sides();
                    double x0 = cx + Math.cos(a0) * radius;
                    double z0 = cz + Math.sin(a0) * radius;
                    double x1 = cx + Math.cos(a1) * radius;
                    double z1 = cz + Math.sin(a1) * radius;
                    for (int i = 0; i < edgePoints; i++) {
                        double t = i / (double) edgePoints;
                        double x = x0 + (x1 - x0) * t;
                        double z = z0 + (z1 - z0) * t;
                        emitAt(level, ring.particle(),
                                x + (bx - x) * progress,
                                cy + (by - cy) * progress,
                                z + (bz - z) * progress);
                    }
                }
            }
        }
    }

    /** 找到当前维度里本体 boss 的位置（供消散粒子汇聚用）。 */
    private static double[] bossCenter(ServerLevel level, BossArenaData data) {
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                data.siteX() - RADIUS - 64.0D, level.getMinBuildHeight(), data.siteZ() - RADIUS - 64.0D,
                data.siteX() + RADIUS + 64.0D, level.getMaxBuildHeight(), data.siteZ() + RADIUS + 64.0D);
        for (DivineBoss boss : level.getEntitiesOfClass(DivineBoss.class, box)) {
            if (!boss.isClone() && boss.isAlive()) {
                return new double[]{boss.getX(), boss.getY(), boss.getZ()};
            }
        }
        return null;
    }

    /**
     * 半径 5 的"光柱"（用粒子堆出来）：24 道螺旋 + 中心密实光核，每 tick 上百颗粒子，
     * 保证足够密集、远看也像一道通天的白色光柱。
     */
    private static void emitPillar(ServerLevel level, BossArenaData data, int tick) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double base = Double.isNaN(data.arenaY()) ? 64.0D : data.arenaY();
        int angles = 16;
        int layers = 8;
        for (int i = 0; i < angles; i++) {
            double angle = (i / (double) angles) * Math.PI * 2.0D + tick * 0.28D;
            double x = cx + Math.cos(angle) * PILLAR_RADIUS;
            double z = cz + Math.sin(angle) * PILLAR_RADIUS;
            for (int layer = 0; layer < layers; layer++) {
                double y = base + layer * (PILLAR_HEIGHT / (double) layers);
                emitAt(level, layer % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT, x, y, z);
            }
        }
        // 中心光核：双色交替、更密
        for (int layer = 0; layer < 16; layer++) {
            double y = base + layer * (PILLAR_HEIGHT / 16.0D);
            emitAt(level, ParticleTypes.END_ROD, cx, y, cz);
            emitAt(level, ParticleTypes.SOUL_FIRE_FLAME, cx, y + 0.6D, cz);
            emitAt(level, ParticleTypes.ELECTRIC_SPARK, cx, y + 1.2D, cz);
        }
    }

    /**
     * 中心 10×10 区域像瀑布一样向下倾倒场地材料：同一股水流在<b>高、中、落地</b>三个高度都发粒子，
     * 落地处再用方块碎屑粒子炸开，看起来就是"材料从天上流下来、落到地面摊开"。
     */
    private static void emitMaterialRain(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                         Job job) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        Block[] palette = paletteFor(kind);
        for (int i = 0; i < 40; i++) {
            double dx = (level.random.nextDouble() - 0.5D) * 10.0D;
            double dz = (level.random.nextDouble() - 0.5D) * 10.0D;
            BlockState state = palette[level.random.nextInt(palette.length)].defaultBlockState();
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, state);
            BlockParticleOption debris = new BlockParticleOption(ParticleTypes.BLOCK, state);
            emitAt(level, dust, cx + dx, job.y0 + 30.0D, cz + dz);
            emitAt(level, dust, cx + dx, job.y0 + 18.0D, cz + dz);
            emitAt(level, dust, cx + dx, job.y0 + 8.0D, cz + dz);
            emitAt(level, debris, cx + dx, job.y0 + 1.2D, cz + dz);
        }
    }

    /** 把 1 个粒子发给范围内所有玩家（服务端默认 32 格范围太近，演出会看不见）。 */
    private static void emitAt(ServerLevel level, ParticleOptions particle, double x, double y, double z) {
        double limit = PARTICLE_RANGE * PARTICLE_RANGE;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= limit) {
                // 注意：单人版 sendParticles 的第三个参数是 boolean force（跳过距离裁剪），不能省
                level.sendParticles(player, particle, true, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    // ==================================================================
    // 补齐（每 20 秒）
    // ==================================================================

    private static boolean advanceRefill(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                         RefillJob job) {
        if (Double.isNaN(data.arenaY())) {
            return true;
        }
        int y0 = (int) Math.round(data.arenaY() - 1.0D);
        long seed = arenaSeed(data);
        int budget = REFILL_CHECKS_PER_TICK;

        int size = RADIUS * 2 + 1;
        int total = size * size;
        while (budget > 0 && job.index < total) {
            int dx = job.index % size - RADIUS;
            int dz = job.index / size - RADIUS;
            job.index++;
            if (dx * dx + dz * dz > RADIUS * RADIUS) {
                continue;
            }
            budget--;
            int x = data.siteX() + dx;
            int z = data.siteZ() + dz;
            BlockState decor = decorBlock(kind, seed, data.siteX(), data.siteZ(), x, z);
            BlockState want = decor != null ? decor : pickSpikeBlock(kind, seed, x, y0, z);
            for (int layer = 0; layer < FLOOR_DEPTH; layer++) {
                BlockPos pos = new BlockPos(x, y0 - layer, z);
                if (level.getBlockState(pos).getBlock() != want.getBlock()) {
                    level.setBlock(pos, want, 2);
                }
            }
        }
        if (job.index < total) {
            return false;
        }

        List<SpikeBlock> spikes = spikes(data);
        while (budget > 0 && job.spikeIndex < spikes.size()) {
            SpikeBlock block = spikes.get(job.spikeIndex++);
            int x = block.x();
            int y = y0 + block.y();
            int z = block.z();
            BlockState want = pickBlock(kind, seed, x, y, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).getBlock() != want.getBlock()) {
                level.setBlock(pos, want, 2);
            }
            budget--;
        }
        return job.spikeIndex >= spikes.size();
    }

    // ==================================================================
    // 随机形状（由选址坐标推导，保证可重现）
    // ==================================================================

    private static long arenaSeed(BossArenaData data) {
        return data.siteX() * 341873128712L + data.siteZ() * 132897987541L;
    }

    private static Block[] paletteFor(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> SELF_PALETTE;
            case BEAST -> BEAST_PALETTE;
            case HE -> HE_PALETTE;
        };
    }

    private static BlockState pickBlock(DivineBoss.Kind kind, long seed, int x, int y, int z) {
        Block[] palette = paletteFor(kind);
        long hash = seed ^ (x * 73856093L) ^ (y * 83492791L) ^ (z * 19349663L);
        int index = (int) Math.floorMod(hash, (long) palette.length);
        return palette[index].defaultBlockState();
    }

    /**
     * 尖刺：<b>向内倾斜的爪子</b> ——
     * 根部一定在半径 50 以外（58~94 格），尖端朝圆心方向倾斜，所以尖端可以伸进半径 50 以内；
     * 底部着地、往上逐层收窄并向内偏移，最后收成朝向圆心的尖。
     */
    private static List<SpikeBlock> spikes(BossArenaData data) {
        java.util.Random random = new java.util.Random(arenaSeed(data) ^ 0x2545F4914F6CDD1DL);
        int count = SPIKE_MIN_COUNT + random.nextInt(SPIKE_MAX_COUNT - SPIKE_MIN_COUNT + 1);
        java.util.Set<Long> cells = new java.util.HashSet<>();
        List<SpikeBlock> blocks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double baseDistance = SPIKE_INNER_RADIUS + 8.0D
                    + random.nextDouble() * (RADIUS - 6.0D - SPIKE_INNER_RADIUS - 8.0D);
            double lean = SPIKE_MIN_LEAN + random.nextDouble() * (SPIKE_MAX_LEAN - SPIKE_MIN_LEAN);
            double tipDistance = Math.max(6.0D, baseDistance - lean);
            double bx = data.siteX() + Math.cos(angle) * baseDistance;
            double bz = data.siteZ() + Math.sin(angle) * baseDistance;
            double tx = data.siteX() + Math.cos(angle) * tipDistance;
            double tz = data.siteZ() + Math.sin(angle) * tipDistance;
            double baseRadius = SPIKE_MIN_BASE_RADIUS
                    + random.nextDouble() * (SPIKE_MAX_BASE_RADIUS - SPIKE_MIN_BASE_RADIUS);
            int height = SPIKE_MIN_HEIGHT
                    + random.nextInt(SPIKE_MAX_HEIGHT - SPIKE_MIN_HEIGHT + 1);
            for (int layer = 0; layer < height; layer++) {
                double t = height <= 1 ? 0.0D : layer / (double) (height - 1);
                // 每一层同时"向内偏移"与"缩小半径"，叠出向内倾斜的爪子
                double cx = bx + (tx - bx) * t;
                double cz = bz + (tz - bz) * t;
                int r = (int) Math.round(baseRadius * (1.0D - t));
                int radiusSq = r * r;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx * dx + dz * dz > radiusSq) {
                            continue;
                        }
                        int x = (int) Math.round(cx) + dx;
                        int z = (int) Math.round(cz) + dz;
                        int y = layer + 1;
                        // 只放这一层自己的方块（不再"从地面补到顶端"，所以悬空的爪尖不会连到地面）
                        if (cells.add(BlockPos.asLong(x, y, z))) {
                            blocks.add(new SpikeBlock(x, y, z));
                        }
                    }
                }
            }
        }
        return blocks;
    }

    /** 尖刺上的一个方块：y 是相对台面的层数（1 = 台面上第一层）。 */
    private record SpikeBlock(int x, int y, int z) {
    }

    /** 已被吸收、等着出现在圆环上的方块（arriveTick = 到哪个 tick 才放下去）。 */
    private record PendingRing(BlockState state, int arriveTick) {
    }

    // ==================================================================
    // 召唤 / 重生
    // ==================================================================

    private static void spawnBoss(ServerLevel level, DivineBoss.Kind kind, BossArenaData data, Job job) {
        // 防重：仪式中途重启服务器时，世界里可能已经有这一只 boss 了，不要再召一只
        double sx = data.siteX() + 0.5D;
        double sy = job.y0 + 1.0D;
        double sz = data.siteZ() + 0.5D;
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                sx - 32.0D, sy - 32.0D, sz - 32.0D, sx + 32.0D, sy + 32.0D, sz + 32.0D);
        for (DivineBoss existing : level.getEntitiesOfClass(DivineBoss.class, box)) {
            if (!existing.isClone()) {
                return;
            }
        }
        EntityType<? extends DivineBoss> type = switch (kind) {
            case SELF -> ModEntities.SELF_BOSS.get();
            case BEAST -> ModEntities.BEAST_BOSS.get();
            case HE -> ModEntities.HE_BOSS.get();
        };
        DivineBoss boss = type.create(level);
        if (boss == null) {
            return;
        }
        boss.moveTo(data.siteX() + 0.5D, job.y0 + 1.0D, data.siteZ() + 0.5D,
                level.getRandom().nextFloat() * 360.0F, 0.0F);
        boss.setHome(data.siteX() + 0.5D, job.y0 + 1.0D, data.siteZ() + 0.5D);
        boss.setPacified(data.pacified());
        data.setArenaY(job.y0 + 1.0D);
        level.addFreshEntity(boss);
        data.clearCrystal();
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.translatable("divinebeast.msg.boss.arena",
                    boss.getDisplayName(), data.siteX() + 0.5D, data.siteZ() + 0.5D));
        }
        LOGGER.info("[divinebeast] {} 已在中立 boss 竞技场 ({}, {}, {}) 降临",
                boss.getDisplayName().getString(), data.siteX(), job.y0 + 1, data.siteZ());
    }

    private static void respawnBoss(ServerLevel level, DivineBoss.Kind kind, BossArenaData data) {
        EntityType<? extends DivineBoss> type = switch (kind) {
            case SELF -> ModEntities.SELF_BOSS.get();
            case BEAST -> ModEntities.BEAST_BOSS.get();
            case HE -> ModEntities.HE_BOSS.get();
        };
        DivineBoss boss = type.create(level);
        if (boss == null) {
            return;
        }
        double x = data.siteX() + 0.5D;
        double y = Double.isNaN(data.arenaY()) ? level.getSeaLevel() + 1.0D : data.arenaY();
        double z = data.siteZ() + 0.5D;
        boss.moveTo(x, y, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        boss.setHome(x, y, z);
        boss.restoreAwakenings(data.awakenings());
        boss.setPacified(data.pacified());
        level.addFreshEntity(boss);
        data.setRespawnAt(-1L);
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.translatable("divinebeast.msg.boss.reborn",
                    boss.getDisplayName()));
        }
        LOGGER.info("[divinebeast] {} 已在竞技场原位重新凝聚（觉醒 {} 层）",
                boss.getDisplayName().getString(), data.awakenings());
    }

    /**
     * 找台面高度：从给定起点往下找第一块"非空气、非流体、非基岩"的方块。
     */
    private static int findGround(ServerLevel level, int x, int z) {
        boolean overworld = Level.OVERWORLD.equals(level.dimension());
        int startY;
        if (overworld) {
            startY = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z),
                    level.getMaxBuildHeight() - 2);
        } else {
            startY = 100;
        }
        int found = Math.max(level.getMinBuildHeight() + 2, startY);
        for (int y = startY; y > level.getMinBuildHeight() + 1; y--) {
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.BEDROCK)) {
                found = y;
                break;
            }
        }
        return overworld ? Math.max(found, level.getSeaLevel() + 1) : found;
    }

    // ==================================================================
    // 工具
    // ==================================================================

    private static void broadcast(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(message);
        }
    }

    private static Component bossName(DivineBoss.Kind kind) {
        return switch (kind) {
            case SELF -> Component.translatable("entity.divinebeast.self_boss");
            case BEAST -> Component.translatable("entity.divinebeast.beast_boss");
            case HE -> Component.translatable("entity.divinebeast.he_boss");
        };
    }

    /** 把三个维度各自的场地坐标推给该玩家（罗盘 HUD 用）。 */
    private static void sendArenaInfo(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        ResourceKey<Level>[] keys = new ResourceKey[]{Level.OVERWORLD, Level.NETHER, Level.END};
        for (ResourceKey<Level> key : keys) {
            DivineBoss.Kind kind = kindFor(key);
            ServerLevel level = server.getLevel(key);
            if (kind == null || level == null) {
                continue;
            }
            BossArenaData data = BossArenaData.of(level);
            Networking.sendToPlayer(player, new ArenaInfoMessage(kind.ordinal(), data.isChosen(),
                    key.location().toString(), data.siteX(), data.siteZ()));
        }
    }

    // ==================================================================
    // 内存态
    // ==================================================================

    /** 一次仪式的进度。 */
    private static final class Summon {
        int stage = STAGE_INTRO;
        int timer;
        /** 仪式总时钟（与阶段 timer 不同，不会在换阶段时归零） */
        int clock;
        boolean bossSpawned;
        /** 台面完成后停止旋转，多余的方块留在空中 */
        boolean rotationStopped;
        /** 连续失败次数（兜底也失败就放弃仪式，避免每 tick 报错） */
        int failures;
        /** 圆环最高点（世界高度限制往下留余量；地狱可以贴到上限） */
        int ringTopY = 300;
        /** 圆环半径列表：先建初始 5 个"一格方块"的细环，不够再加 3 格圆柱环，最后不均匀外扩 */
        final List<Double> ringRadii = new ArrayList<>();
        /** 每个环是不是"半径 3 的圆柱环"（false = 一格方块的细环） */
        final List<Integer> ringStage = new ArrayList<>();
        /** 阶段 1 的加粗进度：管半径 1→2→3，每个半径由外向内逐个环加粗 */
        int tubeStageCursor = 1;
        int tubeRingCursor = -1;
        /** 环构建阶段：0 = 初始 5 细环；1 = 由外向内加 3 格圆柱环；2 = 不均匀构建 */
        int ringPhase;
        /** 阶段 1 里下一个要插环的间隙序号（0 = 最外一对） */
        int fatInsertCursor;
        /** 每个环已占用的方块数（含厚度层） */
        final List<Integer> ringUsed = new ArrayList<>();
        /** 每个环的槽位总数（周长 × 厚度） */
        final List<Integer> ringSlots = new ArrayList<>();
        /** 空中圆环上的真实方块坐标（实测 setBlock 放置，不用实体） */
        final List<BlockPos> orbitCells = new ArrayList<>();
        /** 圆环方块的快速索引（吸收法阵清场时不能把它们也清掉） */
        final java.util.HashSet<Long> ringKeys = new java.util.HashSet<>();
        /** 圆环里"能用来做场地"的方块，浇筑时按顺序消耗 */
        final java.util.ArrayDeque<BlockPos> usableCells = new java.util.ArrayDeque<>();
        /** 已经被吸收、但还没出现在圆环上的方块（光束散了才抵达） */
        final java.util.ArrayDeque<PendingRing> pendingRing = new java.util.ArrayDeque<>();
        final Job job = new Job();

        Summon() {
        }
    }

    /** 施工进度。 */
    private static final class Job {
        int y0 = Integer.MIN_VALUE;
        boolean chunksLoaded;
        int chunkCursor;
        int chunkWidth;
        int chunkTotal;
        int minCx;
        int minCz;
        int maxCx;
        int maxCz;
        int centerX;
        int centerZ;
        long seed;
        int[] columnsX;
        int[] columnsZ;
        /** 台面浇注进度（按"由中心向外"排好序） */
        int cursor;
        /** 清场进度：-1 = 还没开始 */
        int clearCursor = -1;
        int clearY;
        /** 流体清扫进度：-1 = 还没开始 */
        int fluidCursor = -1;
        /** 总清理进度：-1 = 还没开始 */
        int cleanCursor = -1;
        int cleanY;
        /** 本次建造出来的方块（总清理时保留，其余一律清掉） */
        final java.util.HashSet<Long> protectedKeys = new java.util.HashSet<>();
        /** 清除掉的水 / 岩浆数量（结束时把最多的那种铺到最外圈） */
        int waterCleared;
        int lavaCleared;
        /** 每 tick 的粒子喷流额度 */
        int jetBudget = 120;
        /** 尖刺 */
        List<SpikeBlock> spikes;
        int spikeIndex;
        int spikeLayer = 1;
        boolean wallDone;

        Job() {
        }
    }

    /** 一次补齐的进度。 */
    private static final class RefillJob {
        int index;
        int spikeIndex;
        int spikeLayer = 1;

        RefillJob() {
        }
    }
}
