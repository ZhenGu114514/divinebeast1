package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.skill.SkillSystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.BlockEvent;

/**
 * 第 1 批材料（虚界粒子 / 实界粒子）的获取途径：
 * <ul>
 *   <li>击杀生物：情绪越高，虚粒掉率越高（15%~40%）；另有 10% 掉实粒；</li>
 *   <li>挖掘石质 / 深板岩 / 下界岩 / 末地石：2% 概率掉落实粒。</li>
 * </ul>
 */
public final class ParticleDrops {

    private ParticleDrops() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(ParticleDrops::onDeath);
        MinecraftForge.EVENT_BUS.addListener(ParticleDrops::onBreak);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player || event.getEntity().level().isClientSide) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }
        double emotion = SkillSystem.emotionOf(player);
        double voidChance = 0.15D + emotion / SkillSystem.MAX_EMOTION * 0.25D;
        if (player.getRandom().nextDouble() < voidChance) {
            event.getEntity().spawnAtLocation(new ItemStack(ModItems.VOID_PARTICLE.get()));
        }
        if (player.getRandom().nextDouble() < 0.10D) {
            event.getEntity().spawnAtLocation(new ItemStack(ModItems.REAL_PARTICLE.get()));
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState state = event.getState();
        boolean stoneLike = state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.NETHERRACK) || state.is(Blocks.END_STONE);
        if (stoneLike && player.getRandom().nextDouble() < 0.02D) {
            var pos = event.getPos();
            serverLevel.addFreshEntity(new ItemEntity(serverLevel,
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    new ItemStack(ModItems.REAL_PARTICLE.get())));
        }
    }
}
