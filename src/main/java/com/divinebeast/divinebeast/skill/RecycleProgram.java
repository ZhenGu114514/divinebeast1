package com.divinebeast.divinebeast.skill;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * 第 4 批：回收程序事件。
 *
 * <p>情绪值拉满时会随机触发"回收程序"：玩家被接管 15 秒，每 20 tick 抽干周围最近的生物（8 点魔法伤害）
 * 并回复自身生命；队友可以用「实界粒子」右键被接管的玩家，把回收程序压制掉。
 */
public final class RecycleProgram {

    private static final String K_UNTIL = "divinebeast.recycle_until";
    private static final String K_COOLDOWN = "divinebeast.recycle_cd";
    private static final int DURATION_TICKS = 300;
    private static final int COOLDOWN_TICKS = 2400;

    private RecycleProgram() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(RecycleProgram::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(RecycleProgram::onEntityInteract);
    }

    public static boolean isPossessed(Player player) {
        long until = player.getPersistentData().getLong(K_UNTIL);
        return until > 0L && player.level().getGameTime() < until;
    }

    /** 外部（如虚界）强制打断接管。 */
    public static void clearPossession(ServerPlayer player) {
        player.getPersistentData().putLong(K_UNTIL, 0L);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        // 虚界中：情绪满格但永远不会被回收程序接管
        if (com.divinebeast.divinebeast.world.VoidSeaSystem.isInVoidSea(player)) {
            clearPossession(player);
            return;
        }
        var data = player.getPersistentData();
        long now = player.level().getGameTime();
        long until = data.getLong(K_UNTIL);
        if (until <= 0L) {
            // 触发判定：情绪拉满 + 冷却结束 + 随机概率；佩戴回收抑制器时永不触发
            if (SkillSystem.emotionOf(player) >= SkillSystem.MAX_EMOTION
                    && now >= data.getLong(K_COOLDOWN)
                    && !data.getBoolean("divinebeast.recycle_suppressed")
                    && player.getRandom().nextInt(400) == 0) {
                data.putLong(K_UNTIL, now + DURATION_TICKS);
                data.putLong(K_COOLDOWN, now + COOLDOWN_TICKS);
                broadcastNearby(player, Component.translatable("divinebeast.recycle.start")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.7F, 0.6F);
            }
            return;
        }
        if (now >= until) {
            data.putLong(K_UNTIL, 0L);
            data.putFloat("divinebeast.emotion", 0.0F);
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
            broadcastNearby(player, Component.translatable("divinebeast.recycle.end")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (now % 20L != 0L) {
            return;
        }
        player.displayClientMessage(Component.translatable("divinebeast.recycle.running")
                .withStyle(ChatFormatting.DARK_RED), true);
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(10.0D),
                entity -> entity != player && entity.isAlive() && !(entity instanceof Player));
        for (LivingEntity target : targets) {
            target.hurt(player.damageSources().magic(), 8.0F);
            player.heal(2.0F);
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                    target.getX(), target.getY() + 1.0D, target.getZ(), 12,
                    0.3D, 0.6D, 0.3D, 0.02D);
        }
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof ServerPlayer victim)
                || !(event.getEntity() instanceof ServerPlayer rescuer)) {
            return;
        }
        if (!isPossessed(victim)) {
            return;
        }
        ItemStack stack = rescuer.getItemInHand(event.getHand());
        if (stack.isEmpty() || !stack.is(ModItems.REAL_PARTICLE.get())) {
            rescuer.displayClientMessage(Component.translatable("divinebeast.recycle.rescue_hint")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!rescuer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        victim.getPersistentData().putLong(K_UNTIL, 0L);
        victim.getPersistentData().putFloat("divinebeast.emotion", 0.0F);
        victim.removeEffect(MobEffects.WEAKNESS);
        broadcastNearby(victim, Component.translatable("divinebeast.recycle.rescued")
                .withStyle(ChatFormatting.AQUA));
        if (victim.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                    victim.getX(), victim.getY() + 1.0D, victim.getZ(), 24,
                    0.5D, 0.8D, 0.5D, 0.1D);
        }
        event.setCanceled(true);
    }

    private static void broadcastNearby(ServerPlayer center, Component message) {
        if (center.level() instanceof ServerLevel serverLevel) {
            for (ServerPlayer player : serverLevel.players()) {
                if (player.distanceToSqr(center) < 64.0D * 64.0D) {
                    player.sendSystemMessage(message.copy().withStyle(ChatFormatting.DARK_RED));
                }
            }
        }
    }
}
