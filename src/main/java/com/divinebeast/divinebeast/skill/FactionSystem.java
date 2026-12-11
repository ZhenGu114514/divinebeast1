package com.divinebeast.divinebeast.skill;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.BlockEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 第 6 批：阵营声望（神话族 / 智械 / 异族）。
 *
 * <p>获得方式：击杀敌对生物 → 异族 +1；挖掘石质方块（2%）→ 智械 +1；
 * 击杀三柱神 → 神话族 +5；使用阵营祭品 → 对应阵营 +5。
 *
 * <p>声望用途：
 * <ul>
 *   <li>每 10 点：神话族 → 最大生命 +2；智械 → 攻击 +2；异族 → 移速 +1%</li>
 *   <li>满 50 点：神话族受伤 -10%；智械攻击附加 2 点；异族 10% 闪避</li>
 *   <li>10 / 25 / 50 里程碑：各奖励 1 技能点</li>
 * </ul>
 */
public final class FactionSystem {

    public static final int MYTH = 0;
    public static final int MACHINE = 1;
    public static final int ALIEN = 2;
    private static final String[] KEYS = {
            "divinebeast.rep_myth", "divinebeast.rep_machine", "divinebeast.rep_alien"
    };
    private static final String[] MOD_KEYS = {"rep_myth", "rep_machine", "rep_alien"};
    private static final int[] MILESTONES = {10, 25, 50};

    private FactionSystem() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(FactionSystem::onDeath);
        MinecraftForge.EVENT_BUS.addListener(FactionSystem::onBreak);
        MinecraftForge.EVENT_BUS.addListener(FactionSystem::onHurt);
        MinecraftForge.EVENT_BUS.addListener(FactionSystem::onPlayerTick);
    }

    public static int rep(Player player, int faction) {
        return player.getPersistentData().getInt(KEYS[faction]);
    }

    /** 外部（阵营祭品）增加声望。 */
    public static void addRep(ServerPlayer player, int faction, int amount) {
        add(player, faction, amount);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player || !(event.getSource().getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        add(killer, ALIEN, 1);
        if (event.getEntity() instanceof com.divinebeast.divinebeast.boss.PillarGod) {
            add(killer, MYTH, 5);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        var state = event.getState();
        boolean stone = state.is(net.minecraft.world.level.block.Blocks.STONE)
                || state.is(net.minecraft.world.level.block.Blocks.DEEPSLATE);
        if (stone && player.getRandom().nextDouble() < 0.02D) {
            add(player, MACHINE, 1);
        }
    }

    private static void onHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (rep(player, MYTH) >= 50) {
                event.setAmount(event.getAmount() * 0.9F);   // 神话族庇护
            }
            if (rep(player, ALIEN) >= 50 && player.getRandom().nextDouble() < 0.10D) {
                event.setCanceled(true);                     // 异族闪避
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.5F, 1.8F);
                return;
            }
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && rep(attacker, MACHINE) >= 50) {
            event.setAmount(event.getAmount() + 2.0F);       // 智械附加伤害
        }
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 40 != 0) {
            return;
        }
        int myth = rep(player, MYTH);
        int machine = rep(player, MACHINE);
        int alien = rep(player, ALIEN);
        apply(player, Attributes.MAX_HEALTH, "myth", myth / 10 * 2.0D);
        apply(player, Attributes.ATTACK_DAMAGE, "machine", machine / 10 * 2.0D);
        applySpeed(player, alien / 10 * 0.01D);
    }

    private static void apply(ServerPlayer player, Attribute attribute, String key, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        UUID id = uuid(key);
        if (instance.getModifier(id) != null) {
            instance.removeModifier(id);
        }
        if (amount != 0.0D) {
            instance.addPermanentModifier(new AttributeModifier(id, "divinebeast_rep_" + key,
                    amount, AttributeModifier.Operation.ADDITION));
        }
    }

    private static void applySpeed(ServerPlayer player, double percentage) {
        AttributeInstance instance = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (instance == null) {
            return;
        }
        UUID id = uuid("alien_speed");
        if (instance.getModifier(id) != null) {
            instance.removeModifier(id);
        }
        if (percentage != 0.0D) {
            instance.addPermanentModifier(new AttributeModifier(id, "divinebeast_rep_alien_speed",
                    percentage, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static UUID uuid(String key) {
        return UUID.nameUUIDFromBytes(("divinebeast/faction/" + key).getBytes(StandardCharsets.UTF_8));
    }

    private static void add(ServerPlayer player, int faction, int amount) {
        String key = KEYS[faction];
        int old = player.getPersistentData().getInt(key);
        int now = old + amount;
        player.getPersistentData().putInt(key, now);
        for (int milestone : MILESTONES) {
            if (old < milestone && now >= milestone) {
                SkillSystem.addSkillPoints(player, 1);
                player.displayClientMessage(Component.translatable("divinebeast.rep.milestone",
                                Component.translatable("divinebeast.rep_" + faction),
                                milestone)
                        .withStyle(ChatFormatting.GOLD), false);
            }
        }
        player.displayClientMessage(Component.translatable("divinebeast.rep.gain",
                        Component.translatable("divinebeast.rep_" + faction), amount, now)
                .withStyle(ChatFormatting.AQUA), true);
    }
}
