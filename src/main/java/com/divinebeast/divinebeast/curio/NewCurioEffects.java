package com.divinebeast.divinebeast.curio;

import com.divinebeast.divinebeast.item.ModItems;
import com.divinebeast.divinebeast.skill.SkillSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 第 24 批：5 个新饰品（情绪共鸣器 / 回收抑制器 / 神话族遗物 / 虚之海之瓶 / 至上之爱）的专属效果。
 *
 * <p>这些饰品各自拥有独立饰品栏位（见 {@code data/divinebeast/curios/slots/*.json}），
 * 本类只在 Curios 已安装时由模组主类注册。
 */
public final class NewCurioEffects {

    private static final String SLOT_EMOTION = "emotion_resonator";
    private static final String SLOT_RECYCLE = "recycle_suppressor";
    private static final String SLOT_MYTH = "myth_relic";
    private static final String SLOT_VOID_SEA = "void_sea_bottle";
    private static final String SLOT_LOVE = "supreme_love";

    private static final String K_RECYCLE_SUPPRESSED = "divinebeast.recycle_suppressed";

    private static final UUID MYTH_HP_UUID = UUID.nameUUIDFromBytes(
            "divinebeast/myth_relic_max_health".getBytes(StandardCharsets.UTF_8));
    private static final UUID MYTH_ATK_UUID = UUID.nameUUIDFromBytes(
            "divinebeast/myth_relic_attack".getBytes(StandardCharsets.UTF_8));

    private NewCurioEffects() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(NewCurioEffects::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(NewCurioEffects::onHurt);
    }

    // ------------------------------------------------------------------
    // 装备判定
    // ------------------------------------------------------------------

    private static boolean hasInSlot(Player player, String slotId, Item item) {
        Optional<ICuriosItemHandler> optional = CuriosApi.getCuriosInventory(player).resolve();
        if (optional.isPresent()) {
            for (SlotResult result : optional.get().findCurios(slotId)) {
                ItemStack stack = result.stack();
                if (!stack.isEmpty() && stack.is(item)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean wearingEmotion(Player player) {
        return hasInSlot(player, SLOT_EMOTION, ModItems.EMOTION_RESONATOR.get());
    }

    private static boolean wearingRecycle(Player player) {
        return hasInSlot(player, SLOT_RECYCLE, ModItems.RECYCLE_SUPPRESSOR.get());
    }

    private static boolean wearingMyth(Player player) {
        return hasInSlot(player, SLOT_MYTH, ModItems.MYTH_RELIC.get());
    }

    private static boolean wearingVoidSea(Player player) {
        return hasInSlot(player, SLOT_VOID_SEA, ModItems.VOID_SEA_BOTTLE.get());
    }

    private static boolean wearingLove(Player player) {
        return hasInSlot(player, SLOT_LOVE, ModItems.SUPREME_LOVE.get());
    }

    // ------------------------------------------------------------------
    // 每 tick 效果
    // ------------------------------------------------------------------

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        var data = player.getPersistentData();
        // 回收抑制器：把状态写进持久数据，供 RecycleProgram 读取（避免其引用 Curios 类）
        if (player.tickCount % 10 == 0) {
            data.putBoolean(K_RECYCLE_SUPPRESSED, wearingRecycle(player));
        }
        if (player.tickCount % 20 != 0) {
            return;
        }
        // 情绪共鸣器：情绪低于 500 时每秒 +100
        if (wearingEmotion(player) && SkillSystem.emotionOf(player) < 500.0F) {
            SkillSystem.addEmotion(player, 100.0F);
        }
        // 虚之海之瓶：情绪 > 900 时所有正面效果变为 30 级（amplifier 29）
        if (wearingVoidSea(player) && SkillSystem.emotionOf(player) > 900.0F) {
            for (MobEffectInstance effect : new ArrayList<>(player.getActiveEffects())) {
                if (effect.getEffect().isBeneficial() && effect.getAmplifier() < 29) {
                    player.addEffect(new MobEffectInstance(effect.getEffect(),
                            effect.getDuration(), 29, effect.isAmbient(),
                            effect.isVisible(), effect.showIcon()));
                }
            }
        }
        // 神话族遗物：非主世界时生命与攻击力翻倍
        applyMythRelic(player, wearingMyth(player));
    }

    private static void applyMythRelic(ServerPlayer player, boolean wearing) {
        boolean active = wearing && !player.level().dimension().equals(Level.OVERWORLD);
        AttributeInstance health = player.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance attack = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (health != null) {
            boolean has = health.getModifier(MYTH_HP_UUID) != null;
            if (active && !has) {
                health.addTransientModifier(new AttributeModifier(MYTH_HP_UUID,
                        "divinebeast_myth_relic_health", 1.0D,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            } else if (!active && has) {
                health.removeModifier(MYTH_HP_UUID);
                player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
            }
        }
        if (attack != null) {
            boolean has = attack.getModifier(MYTH_ATK_UUID) != null;
            if (active && !has) {
                attack.addTransientModifier(new AttributeModifier(MYTH_ATK_UUID,
                        "divinebeast_myth_relic_attack", 1.0D,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            } else if (!active && has) {
                attack.removeModifier(MYTH_ATK_UUID);
            }
        }
    }

    // ------------------------------------------------------------------
    // 受伤
    // ------------------------------------------------------------------

    private static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0.0F) {
            return;
        }
        if (!wearingLove(player)) {
            return;
        }
        if (breakNearbyBlock(player)) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    /** 至上之爱：不受伤，改为破坏玩家周围一格方块。 */
    private static boolean breakNearbyBlock(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos center = player.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0.0F) {
                        candidates.add(pos);
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            return false;
        }
        BlockPos target = candidates.get(level.getRandom().nextInt(candidates.size()));
        level.destroyBlock(target, false);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D,
                6, 0.4D, 0.4D, 0.4D, 0.02D);
        return true;
    }
}
