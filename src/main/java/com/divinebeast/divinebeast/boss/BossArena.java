package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.net.ArenaInfoMessage;
import com.divinebeast.divinebeast.net.BigTitleMessage;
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
 *   <li>玩家进入 300 格内 → 在坐标点的<b>最高格</b>生成一枚<b>末影水晶</b>
 *       （地狱取"上方基岩上三格"）。</li>
 *   <li>打碎水晶 → <b>半径 100 的圆形法阵</b>展开（一顺一逆双向旋转），
 *       用<b>粒子喷流</b>把场地清空（清到建筑高度上限）。</li>
 *   <li>随后<b>中心 10×10 区域像瀑布一样向下倾倒场地材料</b>，台面按"由中心向外"的顺序铺开，
 *       直到整个圆盘完成。</li>
 *   <li>台面完成后：<b>半径 5 的光柱</b>升起 + <b>屏幕抖动</b>，同时生成该 boss 与场地的尖刺。</li>
 *   <li>光柱持续 <b>10 秒</b>；再过 <b>5 秒</b>，法阵<b>从外向内</b>渐渐消散。</li>
 *   <li>最后在<b>所有玩家屏幕</b>上打出白色粗体大字『我』/『兽』/『祂』（几乎占满屏幕）。</li>
 * </ol>
 *
 * <p><b>场地材质（只用完整方块，随机混铺）</b>：我＝石砖/闪长岩/安山岩/深板岩系；兽＝下界砖+石英系；
 * 祂＝末地石砖+紫珀。尖刺落在半径 50~100 的环带内、由内向外刺出。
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

    // ---- 施工预算 ----
    private static final int CHUNKS_PER_TICK = 1;
    private static final int COLUMNS_PER_TICK = 1024;
    private static final int CLEAR_CHECKS_PER_TICK = 60000;
    private static final int SPIKE_BLOCKS_PER_TICK = 8000;
    private static final int REFILL_CHECKS_PER_TICK = 8000;
    private static final int REFILL_INTERVAL_TICKS = 400;

    // ---- 尖刺（半径 50~100 的环带）----
    private static final double SPIKE_INNER_RADIUS = 50.0D;
    private static final int SPIKE_MIN_COUNT = 14;
    private static final int SPIKE_MAX_COUNT = 24;
    private static final int SPIKE_MIN_LENGTH = 10;
    private static final int SPIKE_MAX_LENGTH = 48;
    private static final double SPIKE_MIN_HALF_WIDTH = 1.5D;
    private static final double SPIKE_MAX_HALF_WIDTH = 5.0D;
    private static final double SPIKE_MIN_HEIGHT = 3.0D;
    private static final double SPIKE_MAX_HEIGHT = 16.0D;

    /** 粒子只发给这个距离内的玩家（字节级开销控制） */
    private static final double PARTICLE_RANGE = 384.0D;

    private static final Block[] SELF_PALETTE = {
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
            Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_DIORITE, Blocks.POLISHED_ANDESITE,
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES,
            Blocks.CRACKED_DEEPSLATE_TILES, Blocks.CHISELED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE
    };
    private static final Block[] BEAST_PALETTE = {
            Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS,
            Blocks.RED_NETHER_BRICKS, Blocks.QUARTZ_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK,
            Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ
    };
    private static final Block[] HE_PALETTE = {
            Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR
    };

    /** 施工 / 仪式进度（内存态，丢失后从头重来，结果幂等） */
    private static final Map<ResourceKey<Level>, Summon> SUMMONS = new HashMap<>();
    /** 补齐进度 */
    private static final Map<ResourceKey<Level>, RefillJob> REFILLS = new HashMap<>();

    private BossArena() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(BossArena::onLevelTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossArena::onBossDeath);
        MinecraftForge.EVENT_BUS.addListener(BossArena::onPlayerDeath);
        // 登录时把三个维度的场地坐标推给客户端（罗盘 HUD）
        MinecraftForge.EVENT_BUS.addListener(BossArena::onPlayerLogin);
    }

    // ==================================================================
    // 事件
    // ==================================================================

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sendArenaInfo(player);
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
        Entity killer = event.getSource().getEntity();
        boolean combatOver = boss.onDefeated(killer == null ? null : killer.getDisplayName());
        if (!combatOver) {
            event.setCanceled(true);
            return;
        }
        if (boss.level() instanceof ServerLevel serverLevel) {
            BossArenaData data = BossArenaData.of(serverLevel);
            if (!data.pacified()) {
                data.setPacified(true);
                LOGGER.info("[divinebeast] {} 已被首次击败 → 进入交易形态（免疫伤害 / 不攻击 / 只能交易）",
                        boss.getDisplayName().getString());
                broadcast(serverLevel, Component.translatable("divinebeast.msg.boss.pacified",
                        boss.getDisplayName()));
            }
        }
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
        BossArenaData data = BossArenaData.of(level);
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
            case PHASE_RITUAL -> tickRitual(level, kind, data);
            default -> chooseSite(level, data);
        }
    }

    /** 完成后的常规维护：每 20 秒补齐场地。 */
    private static void tickDone(ServerLevel level, DivineBoss.Kind kind, BossArenaData data) {
        if (!anyPlayerNear(level, data)) {
            return;
        }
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
        EndCrystal crystal = new EndCrystal(level, x + 0.5D, y, z + 0.5D);
        crystal.setShowBottom(false);
        level.addFreshEntity(crystal);
        data.setCrystal(crystal.getUUID(), y);
        data.setPhase(PHASE_CRYSTAL);
        broadcast(level, Component.translatable("divinebeast.msg.boss.crystal", bossName(kind)));
        LOGGER.info("[divinebeast] {} 场地的末影水晶已投放于 ({}, {}, {})",
                level.dimension().location(), x, y, z);
    }

    /** 水晶所在高度：主世界/末地取最高格，地狱取"上方基岩上三格"。 */
    private static int crystalY(ServerLevel level, int x, int z) {
        if (Level.NETHER.equals(level.dimension())) {
            for (int y = level.getMaxBuildHeight() - 2; y > level.getMinBuildHeight(); y--) {
                if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.BEDROCK)) {
                    return y + 3;
                }
            }
            return 124;
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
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
        broadcast(level, Component.translatable("divinebeast.msg.boss.ritual"));
        LOGGER.info("[divinebeast] {} 的召唤仪式开始", level.dimension().location());
    }

    // ==================================================================
    // 仪式：法阵 → 清场 → 浇注 → 光柱 → 消散 → 大字
    // ==================================================================

    private static final int STAGE_INTRO = 0;
    private static final int STAGE_RAISE = 1;
    private static final int STAGE_PILLAR = 2;
    private static final int STAGE_FADE = 3;
    private static final int STAGE_TITLE = 4;
    private static final int STAGE_DONE = 5;

    private static void tickRitual(ServerLevel level, DivineBoss.Kind kind, BossArenaData data) {
        Summon summon = SUMMONS.computeIfAbsent(level.dimension(), key -> new Summon());
        try {
            switch (summon.stage) {
                case STAGE_INTRO -> {
                    emitCircle(level, data, summon.timer);
                    if (++summon.timer >= INTRO_TICKS) {
                        summon.stage = STAGE_RAISE;
                        summon.timer = 0;
                    }
                }
                case STAGE_RAISE -> {
                    emitCircle(level, data, summon.timer);
                    if (advanceBuild(level, kind, data, summon)) {
                        summon.stage = STAGE_PILLAR;
                        summon.timer = 0;
                        startPillar(level, data);
                    }
                }
                case STAGE_PILLAR -> {
                    emitCircle(level, data, summon.timer);
                    emitPillar(level, data, summon.timer);
                    advanceSpikes(level, kind, data, summon);
                    if (++summon.timer >= PILLAR_TICKS) {
                        summon.stage = STAGE_FADE;
                        summon.timer = 0;
                    }
                }
                case STAGE_FADE -> {
                    emitFadingCircle(level, data, summon.timer);
                    if (++summon.timer >= FADE_TICKS) {
                        summon.stage = STAGE_TITLE;
                        summon.timer = 0;
                        // 所有人屏幕上打出该 boss 的白色大字
                        Networking.sendToAll(new BigTitleMessage(kind.ordinal(), TITLE_TICKS));
                        for (ServerPlayer player : level.players()) {
                            sendArenaInfo(player);
                        }
                    }
                }
                case STAGE_TITLE -> summon.stage = STAGE_DONE;
                default -> {
                    // 演出全部结束：标记完成，转入常规维护（每 20 秒补齐）
                    data.setSpawned(true);
                    data.setPhase(PHASE_DONE);
                    SUMMONS.remove(level.dimension());
                }
            }
        } catch (Throwable t) {
            LOGGER.error("[divinebeast] 召唤仪式异常（已跳过演出）", t);
            data.setPhase(PHASE_DONE);
            SUMMONS.remove(level.dimension());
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
    // 施工：清场 → 浇注台面（由中心向外）→ 尖刺/墙/boss
    // ==================================================================

    /** @return true = 清场与台面都已完成 */
    private static boolean advanceBuild(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                        Summon summon) {
        Job job = summon.job;
        if (job.y0 == Integer.MIN_VALUE) {
            level.getChunk(data.siteX() >> 4, data.siteZ() >> 4);
            job.y0 = findGround(level, data.siteX(), data.siteZ());
            if (Double.isNaN(data.arenaY())) {
                data.setArenaY(job.y0 + 1.0D);
            }
            LOGGER.info("[divinebeast] {} 仪式台面高度 y={}", level.dimension().location(), job.y0);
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
                LOGGER.info("[divinebeast] {} 仪式区块已就绪（{} 个）", level.dimension().location(), job.chunkTotal);
            }
            return false;
        }
        if (job.columnsX == null) {
            job.centerX = data.siteX();
            job.centerZ = data.siteZ();
            job.seed = arenaSeed(data);
            buildColumns(job);
        }
        int maxY = level.getMaxBuildHeight() - 1;
        // ① 清场：粒子喷流 + 挖空（一直到建筑高度上限）
        if (job.clearCursor < 0) {
            job.clearCursor = 0;
            job.clearY = job.y0 + 1;
        }
        if (job.clearCursor < job.columnsX.length) {
            int budget = CLEAR_CHECKS_PER_TICK;
            while (budget > 0 && job.clearCursor < job.columnsX.length) {
                int x = job.columnsX[job.clearCursor];
                int z = job.columnsZ[job.clearCursor];
                while (budget > 0 && job.clearY <= maxY) {
                    BlockPos pos = new BlockPos(x, job.clearY, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        // 粒子喷流：每清掉一块就喷一下（限流）
                        if (job.jetBudget > 0) {
                            job.jetBudget--;
                            emitAt(level, ParticleTypes.SOUL_FIRE_FLAME,
                                    x + 0.5D, job.clearY + 0.5D, z + 0.5D);
                        }
                    }
                    job.clearY++;
                    budget--;
                }
                if (job.clearY > maxY) {
                    job.clearCursor++;
                    job.clearY = job.y0 + 1;
                }
            }
            job.jetBudget = 120;   // 每 tick 的喷流额度
            return false;
        }
        // ② 浇注台面：中心 10×10 像瀑布一样往下倒料，同时由中心向外铺开
        if (job.cursor < job.columnsX.length) {
            int budget = COLUMNS_PER_TICK;
            while (budget-- > 0 && job.cursor < job.columnsX.length) {
                int x = job.columnsX[job.cursor];
                int z = job.columnsZ[job.cursor];
                job.cursor++;
                level.setBlock(new BlockPos(x, job.y0, z), pickBlock(kind, job.seed, x, job.y0, z), 2);
            }
            emitMaterialRain(level, kind, data, job);
            return false;
        }
        return true;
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
            LOGGER.info("[divinebeast] {} 竞技场尖刺 {} 根（半径 {}-{} 环带内）",
                    level.dimension().location(), job.spikes.size(),
                    (int) SPIKE_INNER_RADIUS, (int) (SPIKE_INNER_RADIUS + SPIKE_MAX_LENGTH));
        }
        if (job.spikeIndex < job.spikes.size()) {
            int budget = SPIKE_BLOCKS_PER_TICK;
            while (budget > 0 && job.spikeIndex < job.spikes.size()) {
                SpikeColumn column = job.spikes.get(job.spikeIndex);
                if (job.spikeLayer < 1) {
                    job.spikeLayer = 1;
                }
                while (job.spikeLayer <= column.height() && budget > 0) {
                    int x = column.x();
                    int y = job.y0 + job.spikeLayer;
                    int z = column.z();
                    level.setBlock(new BlockPos(x, y, z), pickBlock(kind, job.seed, x, y, z), 2);
                    job.spikeLayer++;
                    budget--;
                }
                if (job.spikeLayer > column.height()) {
                    job.spikeIndex++;
                    job.spikeLayer = 1;
                }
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

    /** 法阵高度：台面上方一点。 */
    private static double circleY(BossArenaData data) {
        if (!Double.isNaN(data.arenaY())) {
            return data.arenaY() - 0.6D;
        }
        if (!Double.isNaN(data.crystalY())) {
            return data.crystalY() - 0.6D;
        }
        return 64.0D;
    }

    /** 法阵：一顺一逆两道同心圆环持续旋转。 */
    private static void emitCircle(ServerLevel level, BossArenaData data, int tick) {
        if (tick % 2 != 0) {
            return;
        }
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double cy = circleY(data);
        int points = 48;
        for (int i = 0; i < points; i++) {
            double base = (i / (double) points) * Math.PI * 2.0D;
            double forward = base + tick * 0.10D;          // 顺向旋转
            double backward = -base + tick * 0.07D;        // 逆向旋转
            emitAt(level, ParticleTypes.END_ROD,
                    cx + Math.cos(forward) * RADIUS, cy + 0.3D, cz + Math.sin(forward) * RADIUS);
            emitAt(level, ParticleTypes.ENCHANT,
                    cx + Math.cos(backward) * (RADIUS - 6.0D), cy + 0.3D,
                    cz + Math.sin(backward) * (RADIUS - 6.0D));
        }
    }

    /** 法阵由外向内消散。 */
    private static void emitFadingCircle(ServerLevel level, BossArenaData data, int tick) {
        if (tick % 2 != 0) {
            return;
        }
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double cy = circleY(data);
        double radius = RADIUS * (1.0D - tick / (double) FADE_TICKS);
        if (radius < 1.0D) {
            return;
        }
        int points = 40;
        for (int i = 0; i < points; i++) {
            double angle = (i / (double) points) * Math.PI * 2.0D + tick * 0.05D;
            emitAt(level, ParticleTypes.END_ROD,
                    cx + Math.cos(angle) * radius, cy + 0.3D, cz + Math.sin(angle) * radius);
            emitAt(level, ParticleTypes.ENCHANT,
                    cx + Math.cos(-angle) * Math.max(1.0D, radius - 4.0D), cy + 0.6D,
                    cz + Math.sin(-angle) * Math.max(1.0D, radius - 4.0D));
        }
    }

    /** 半径 5 的光柱：从台面直冲天空。 */
    private static void emitPillar(ServerLevel level, BossArenaData data, int tick) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double base = circleY(data) + 1.0D;
        int points = 12;
        for (int i = 0; i < points; i++) {
            double angle = (i / (double) points) * Math.PI * 2.0D + tick * 0.15D;
            double x = cx + Math.cos(angle) * PILLAR_RADIUS;
            double z = cz + Math.sin(angle) * PILLAR_RADIUS;
            for (int step = 0; step < 4; step++) {
                emitAt(level, ParticleTypes.END_ROD, x, base + step * (PILLAR_HEIGHT / 4.0D), z);
            }
        }
        // 中心柱：火柱
        for (int step = 0; step < 6; step++) {
            emitAt(level, ParticleTypes.FLAME, cx, base + step * 3.0D, cz);
        }
    }

    /** 中心 10×10 区域像瀑布一样向下倾倒场地材料。 */
    private static void emitMaterialRain(ServerLevel level, DivineBoss.Kind kind, BossArenaData data,
                                         Job job) {
        double cx = data.siteX() + 0.5D;
        double cz = data.siteZ() + 0.5D;
        double top = job.y0 + 14.0D;
        Block[] palette = paletteFor(kind);
        for (int i = 0; i < 20; i++) {
            double dx = (level.random.nextDouble() - 0.5D) * 10.0D;
            double dz = (level.random.nextDouble() - 0.5D) * 10.0D;
            BlockState state = palette[level.random.nextInt(palette.length)].defaultBlockState();
            emitAt(level, new BlockParticleOption(ParticleTypes.FALLING_DUST, state),
                    cx + dx, top, cz + dz);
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
            BlockState want = pickBlock(kind, seed, x, y0, z);
            BlockPos pos = new BlockPos(x, y0, z);
            if (level.getBlockState(pos).getBlock() != want.getBlock()) {
                level.setBlock(pos, want, 2);
            }
        }
        if (job.index < total) {
            return false;
        }

        List<SpikeColumn> spikes = spikes(data);
        while (budget > 0 && job.spikeIndex < spikes.size()) {
            SpikeColumn column = spikes.get(job.spikeIndex);
            if (job.spikeLayer < 1) {
                job.spikeLayer = 1;
            }
            while (job.spikeLayer <= column.height() && budget > 0) {
                int x = column.x();
                int y = y0 + job.spikeLayer;
                int z = column.z();
                BlockState want = pickBlock(kind, seed, x, y, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos).getBlock() != want.getBlock()) {
                    level.setBlock(pos, want, 2);
                }
                job.spikeLayer++;
                budget--;
            }
            if (job.spikeLayer > column.height()) {
                job.spikeIndex++;
                job.spikeLayer = 1;
            }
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
     * 尖刺：全部落在半径 50~100 的环带内 —— 以圆心为中心向外"刺"，从半径 50 起步，
     * 向外同时收窄（半宽 → 0）与降低（高度 → 0），外端是尖的。
     */
    private static List<SpikeColumn> spikes(BossArenaData data) {
        java.util.Random random = new java.util.Random(arenaSeed(data) ^ 0x2545F4914F6CDD1DL);
        int count = SPIKE_MIN_COUNT + random.nextInt(SPIKE_MAX_COUNT - SPIKE_MIN_COUNT + 1);
        List<SpikeColumn> columns = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            int length = SPIKE_MIN_LENGTH + random.nextInt(SPIKE_MAX_LENGTH - SPIKE_MIN_LENGTH + 1);
            double baseHalfWidth = SPIKE_MIN_HALF_WIDTH
                    + random.nextDouble() * (SPIKE_MAX_HALF_WIDTH - SPIKE_MIN_HALF_WIDTH);
            double baseHeight = SPIKE_MIN_HEIGHT
                    + random.nextDouble() * (SPIKE_MAX_HEIGHT - SPIKE_MIN_HEIGHT);
            for (int step = 0; step < length; step++) {
                double t = (double) step / (double) length;
                double distance = SPIKE_INNER_RADIUS + step;
                int px = (int) Math.round(data.siteX() + cos * distance);
                int pz = (int) Math.round(data.siteZ() + sin * distance);
                int halfWidth = (int) Math.round(baseHalfWidth * (1.0D - t));
                int height = (int) Math.round(baseHeight * (1.0D - t));
                if (height <= 0) {
                    continue;
                }
                for (int offset = -halfWidth; offset <= halfWidth; offset++) {
                    int x = px + (int) Math.round(-sin * offset);
                    int z = pz + (int) Math.round(cos * offset);
                    columns.add(new SpikeColumn(x, z, height));
                }
            }
        }
        return columns;
    }

    private record SpikeColumn(int x, int z, int height) {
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
        boolean bossSpawned;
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
        /** 每 tick 的粒子喷流额度 */
        int jetBudget = 120;
        /** 尖刺 */
        List<SpikeColumn> spikes;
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
