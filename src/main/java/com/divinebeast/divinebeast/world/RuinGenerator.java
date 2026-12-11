package com.divinebeast.divinebeast.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.ChunkEvent;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 遗迹结构（区块加载时按坐标哈希确定性地生成）。
 *
 * <p><b>第 14 批安全修复</b>：区块加载事件里只做最轻量的哈希判断并立即返回，
 * 所有世界查询（高度图 / 出生点 / setBlock）都延迟到服务器主线程的下一 tick，
 * 且只操作当前区块内坐标，避免在区块加载线程里触发递归加载导致服务端卡死
 * （表现为液体不流动、无法交互实体、退出世界卡住）。
 */
public final class RuinGenerator {

    private static final Set<String> BUILT = ConcurrentHashMap.newKeySet();
    private static final String[] LOOT_TABLES = {
            "chests/ruin", "chests/machine", "chests/alien", "chests/spirit"
    };

    private RuinGenerator() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(RuinGenerator::onChunkLoad);
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // 只在服务器主线程处理；区块加载线程直接跳过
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
        level.getServer().execute(() -> {
            try {
                build(level, cx, cz, variant);
            } catch (Throwable ignored) {
                // 结构生成失败绝不能影响服务端主线程
            }
        });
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
