package com.divinebeast.divinebeast.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;

import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 遗迹结构（区块加载时按坐标哈希确定性地生成）。
 *
 * <p><b>第 17 批致命卡死修复（真实原因）</b>：{@code MinecraftServer.execute()}
 * 在<b>已经处于服务端主线程</b>时是<b>立即执行</b>的（BlockableEventLoop 的行为），
 * 而区块加载事件又是在主线程"区块生成/加载过程中"触发的——于是上一版所谓的
 * "延迟到下一 tick"实际变成了<b>在区块生成过程中重入世界读写</b>，
 * 在传送到未探索区域（大量区块同时加载）时会造成服务端线程<b>硬死锁</b>：
 * 游戏完全卡死、区块停止加载、无法退出世界（只能任务管理器结束进程）、
 * 日志里也没有任何异常（线程卡住，来不及写日志）。
 *
 * <p>现在改为：区块加载事件里<b>只记录坐标</b>到队列，由
 * {@link TickEvent.ServerTickEvent} 在正常 tick 内取出执行，绝不在区块事件里做任何世界操作。
 * 并且默认<b>关闭</b>（配置 {@code ruin_generation=false}），完全不生成遗迹。
 */
public final class RuinGenerator {

    private static final Set<String> BUILT = ConcurrentHashMap.newKeySet();
    /** 待生成队列：只在 ServerTickEvent 里消费，绝不在区块加载事件内执行 */
    private static final Queue<Runnable> PENDING = new ConcurrentLinkedQueue<>();
    private static final String[] LOOT_TABLES = {
            "chests/ruin", "chests/machine", "chests/alien", "chests/spirit"
    };

    private RuinGenerator() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(RuinGenerator::onChunkLoad);
        MinecraftForge.EVENT_BUS.addListener(RuinGenerator::onServerTick);
    }

    private static boolean enabled() {
        try {
            return com.divinebeast.divinebeast.DivineBeastConfig.RUIN_GENERATION.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (!enabled() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // 只在服务器主线程记录；区块生成线程直接跳过
        if (!level.getServer().isSameThread()) {
            return;
        }
        int cx = event.getChunk().getPos().x;
        int cz = event.getChunk().getPos().z;
        long hash = mix(cx, cz);
        if (Math.floorMod(hash, 90L) != 0L) {
            return;
        }
        String key = level.dimension().location() + ":" + cx + ":" + cz;
        if (!BUILT.add(key)) {
            return;
        }
        int variant = (int) Math.floorMod(hash / 90L, (long) LOOT_TABLES.length);
        // 只入队，不在区块事件里做任何世界操作
        PENDING.offer(() -> build(level, cx, cz, variant));
    }

    /** 每 tick 最多处理少量队列任务，避免传送时大量区块同时入队造成尖峰。 */
    private static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!enabled()) {
            PENDING.clear();
            return;
        }
        for (int i = 0; i < 8; i++) {
            Runnable task = PENDING.poll();
            if (task == null) {
                break;
            }
            try {
                task.run();
            } catch (Throwable ignored) {
                // 结构生成失败绝不能影响服务端主线程
            }
        }
    }

    private static void build(ServerLevel level, int chunkX, int chunkZ, int variant) {
        if (!level.hasChunk(chunkX, chunkZ)) {
            return;
        }
        int wx = chunkX * 16 + 8;
        int wz = chunkZ * 16 + 8;
        BlockPos spawn = level.getSharedSpawnPos();
        if (Math.abs(wx - spawn.getX()) < 400 || Math.abs(wz - spawn.getZ()) < 400) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
        BlockPos center = new BlockPos(wx, y + 1, wz);
        if (!level.getBlockState(center).isAir()) {
            return;
        }
        var floor = switch (variant) {
            case 1 -> Blocks.IRON_BLOCK.defaultBlockState();
            case 2 -> Blocks.HONEYCOMB_BLOCK.defaultBlockState();
            case 3 -> Blocks.PURPUR_BLOCK.defaultBlockState();
            default -> Blocks.OBSIDIAN.defaultBlockState();
        };
        var corner = switch (variant) {
            case 1 -> Blocks.REDSTONE_BLOCK.defaultBlockState();
            case 2 -> Blocks.SHROOMLIGHT.defaultBlockState();
            case 3 -> Blocks.END_STONE.defaultBlockState();
            default -> Blocks.OBSIDIAN.defaultBlockState();
        };
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean isCorner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                level.setBlockAndUpdate(center.offset(dx, 0, dz), isCorner ? corner : floor);
            }
        }
        BlockPos chestPos = center.above();
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(new ResourceLocation("divinebeast", LOOT_TABLES[variant]),
                    level.getRandom().nextLong());
        }
    }

    private static long mix(int cx, int cz) {
        long h = cx * 341873128712L + cz * 132897987541L + 0x5DEECE66DL;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return h;
    }
}
