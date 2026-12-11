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
 * 第 9 批：遗迹结构（区块加载时按坐标哈希确定性地生成）。
 *
 * <p>四种遗迹：
 * <ol>
 *   <li>黑曜石遗迹 —— 5×5 黑曜石平台 + 战利品箱（chests/ruin）</li>
 *   <li>智械遗迹 —— 5×5 铁块平台 + 红石块四角 + 战利品箱（chests/machine）</li>
 *   <li>虫巢 —— 5×5 蜜脾块平台 + 战利品箱（chests/alien）</li>
 *   <li>灵族圣地 —— 5×5 紫珀平台 + 末地石四角 + 战利品箱（chests/spirit）</li>
 * </ol>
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
        int cx = event.getChunk().getPos().x;
        int cz = event.getChunk().getPos().z;
        long hash = mix(cx, cz);
        if (Math.floorMod(hash, 90L) != 0L) {
            return;
        }
        BlockPos spawn = level.getSharedSpawnPos();
        int wx = cx * 16 + 8;
        int wz = cz * 16 + 8;
        if (Math.abs(wx - spawn.getX()) < 400 || Math.abs(wz - spawn.getZ()) < 400) {
            return;
        }
        String key = level.dimension().location() + ":" + cx + ":" + cz;
        if (!BUILT.add(key)) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
        BlockPos center = new BlockPos(wx, y + 1, wz);
        int variant = (int) Math.floorMod(hash / 90L, (long) LOOT_TABLES.length);
        level.getServer().execute(() -> build(level, center, variant));
    }

    private static void build(ServerLevel level, BlockPos center, int variant) {
        if (!level.isLoaded(center) || !level.getBlockState(center).isAir()) {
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
                level.setBlockAndUpdate(center.offset(dx, 0, dz),
                        isCorner ? corner : floor);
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
