package com.divinebeast.divinebeast.world;

import com.divinebeast.divinebeast.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 第 4 批：死亡 → 虚之海 → 捏体回归。
 *
 * <p>玩家背包里带着「虚之海之瓶」死亡时不会真正死去：灵魂被拉进虚界维度（{@code divinebeast:void_sea}），
 * 10 秒后肉体在虚之海中被重新捏塑，传送回死亡地点并以 50% 生命复活（消耗一瓶）。
 */
public final class VoidSeaSystem {

    public static final ResourceKey<Level> VOID_SEA = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation("divinebeast", "void_sea"));
    private static final int VOID_STAY_TICKS = 200;

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    /** 用裂隙主动进入虚界时的返回点（死亡进入走 Pending） */
    private static final Map<UUID, ReturnPoint> RETURN = new HashMap<>();

    private VoidSeaSystem() {
    }

    private static final class ReturnPoint {
        private final ServerLevel level;
        private final Vec3 pos;

        private ReturnPoint(ServerLevel level, Vec3 pos) {
            this.level = level;
            this.pos = pos;
        }
    }

    public static boolean isInVoidSea(Player player) {
        return player.level().dimension().equals(VOID_SEA);
    }

    /** 用虚界裂隙进入虚界（不附加任何负面效果）。 */
    public static void enterByItem(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        ServerLevel voidSea = server == null ? null : server.getLevel(VOID_SEA);
        if (voidSea == null) {
            player.displayClientMessage(Component.translatable("divinebeast.voidsea.no_dimension")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        RETURN.put(player.getUUID(), new ReturnPoint((ServerLevel) player.level(), player.position()));
        player.removeEffect(MobEffects.DARKNESS);
        player.teleportTo(voidSea, 0.5D, 4.0D, 0.5D, player.getYRot(), player.getXRot());
        player.displayClientMessage(Component.translatable("divinebeast.voidsea.enter_item")
                .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.6F, 1.4F);
        // 第 22 批：每次进入虚界，若混沌已败而生命未败，则遇见「生命」
        com.divinebeast.divinebeast.boss.PillarStages.onEnterVoidSea(player);
    }

    /** 用虚界裂隙离开虚界：回到进入前的位置。 */
    public static void leaveByItem(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        ReturnPoint point = RETURN.remove(player.getUUID());
        ServerLevel level = point == null ? null : point.level;
        Vec3 pos = point == null ? null : point.pos;
        if (level == null && server != null) {
            level = server.overworld();
            pos = level.getSharedSpawnPos().getCenter();
        }
        if (level == null || pos == null) {
            return;
        }
        player.removeEffect(MobEffects.DARKNESS);
        player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
        player.displayClientMessage(Component.translatable("divinebeast.voidsea.leave_item")
                .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.6F, 0.8F);
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(VoidSeaSystem::onDeath);
        MinecraftForge.EVENT_BUS.addListener(VoidSeaSystem::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(VoidSeaSystem::onLogout);
        MinecraftForge.EVENT_BUS.addListener(VoidSeaSystem::onLogin);
    }

    private static final class Pending {
        private final ServerPlayer player;
        private final ServerLevel returnLevel;
        private final Vec3 returnPos;
        private int ticks = VOID_STAY_TICKS;

        private Pending(ServerPlayer player, ServerLevel returnLevel, Vec3 returnPos) {
            this.player = player;
            this.returnLevel = returnLevel;
            this.returnPos = returnPos;
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide) {
            return;
        }
        if (PENDING.containsKey(player.getUUID())) {
            event.setCanceled(true);
            player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.3F));
            return;
        }
        if (!consumeBottle(player)) {
            return;   // 没有虚之海之瓶：正常死亡
        }
        MinecraftServer server = player.getServer();
        ServerLevel voidSea = server == null ? null : server.getLevel(VOID_SEA);
        if (voidSea == null) {
            // 维度未加载（数据包缺失）：直接把瓶子还回去，让玩家正常死亡
            player.addItem(new ItemStack(ModItems.VOID_SEA_BOTTLE.get()));
            return;
        }
        event.setCanceled(true);
        PENDING.put(player.getUUID(), new Pending(player, (ServerLevel) player.level(), player.position()));
        player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.3F));
        player.teleportTo(voidSea, 0.5D, 4.0D, 0.5D, player.getYRot(), player.getXRot());
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, VOID_STAY_TICKS, 0));
        com.divinebeast.divinebeast.skill.AdvancementSystem.award(player, "void_sea");
        player.displayClientMessage(Component.translatable("divinebeast.voidsea.enter")
                .withStyle(ChatFormatting.DARK_PURPLE), false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.8F, 0.7F);
        // 第 22 批：死亡进入虚界 → 遇见「生命」
        com.divinebeast.divinebeast.boss.PillarStages.onEnterVoidSea(player);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (isInVoidSea(player)) {
            // 虚界：情绪永远满格，且不会被回收程序接管
            player.getPersistentData().putFloat("divinebeast.emotion",
                    com.divinebeast.divinebeast.skill.SkillSystem.MAX_EMOTION);
            com.divinebeast.divinebeast.skill.RecycleProgram.clearPossession(player);
        }
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null) {
            return;
        }
        if (player.isRemoved() || !player.isAlive()) {
            PENDING.remove(player.getUUID());
            return;
        }
        pending.ticks--;
        if (pending.ticks > 0) {
            return;
        }
        PENDING.remove(player.getUUID());
        ServerLevel level = pending.returnLevel;
        Vec3 pos = pending.returnPos;
        player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
        player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.5F));
        player.removeEffect(MobEffects.DARKNESS);
        player.displayClientMessage(Component.translatable("divinebeast.voidsea.return")
                .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.1F);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Pending pending = PENDING.remove(player.getUUID());
            if (pending != null) {
                // 掉线时绝不传送（传送会加载区块，可能卡住退出流程）：
                // 把返回点记进玩家持久数据，下次登录时再送回。
                var data = player.getPersistentData();
                data.putString("divinebeast.voidsea.return_dim",
                        pending.returnLevel.dimension().location().toString());
                data.putDouble("divinebeast.voidsea.return_x", pending.returnPos.x);
                data.putDouble("divinebeast.voidsea.return_y", pending.returnPos.y);
                data.putDouble("divinebeast.voidsea.return_z", pending.returnPos.z);
                player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.5F));
            }
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        var data = player.getPersistentData();
        if (!data.contains("divinebeast.voidsea.return_dim")) {
            return;
        }
        String dimId = data.getString("divinebeast.voidsea.return_dim");
        double x = data.getDouble("divinebeast.voidsea.return_x");
        double y = data.getDouble("divinebeast.voidsea.return_y");
        double z = data.getDouble("divinebeast.voidsea.return_z");
        data.remove("divinebeast.voidsea.return_dim");
        data.remove("divinebeast.voidsea.return_x");
        data.remove("divinebeast.voidsea.return_y");
        data.remove("divinebeast.voidsea.return_z");
        if (player.getServer() == null) {
            return;
        }
        ResourceLocation location = ResourceLocation.tryParse(dimId);
        ServerLevel target = location == null ? null : player.getServer().getLevel(
                ResourceKey.create(Registries.DIMENSION, location));
        if (target == null) {
            target = player.getServer().overworld();
        }
        player.teleportTo(target, x, y, z, player.getYRot(), player.getXRot());
        player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.5F));
    }

    /** 从背包（含副手）里消耗 1 点虚之海之瓶的耐久；瓶子有 8 点耐久。 */
    private static boolean consumeBottle(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(ModItems.VOID_SEA_BOTTLE.get())) {
                damageBottle(player, stack);
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (!stack.isEmpty() && stack.is(ModItems.VOID_SEA_BOTTLE.get())) {
                damageBottle(player, stack);
                return true;
            }
        }
        return false;
    }

    private static void damageBottle(ServerPlayer player, ItemStack stack) {
        stack.hurtAndBreak(1, player, broken -> player.displayClientMessage(
                Component.translatable("divinebeast.voidsea.bottle_broken")
                        .withStyle(ChatFormatting.DARK_PURPLE), false));
    }
}
