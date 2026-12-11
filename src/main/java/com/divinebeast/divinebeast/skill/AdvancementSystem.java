package com.divinebeast.divinebeast.skill;

import com.divinebeast.divinebeast.boss.BlackHoleBoss;
import com.divinebeast.divinebeast.boss.PillarGod;
import com.divinebeast.divinebeast.boss.SupremeBoss;
import com.divinebeast.divinebeast.boss.TranscenderBoss;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/**
 * 第 8 批：成就系统。
 *
 * <p>成就 JSON 由构建脚本生成（{@code data/divinebeast/advancements/*.json}），
 * 触发方式统一为 {@code minecraft:impossible}，由本类在对应事件里手动授予。
 */
public final class AdvancementSystem {

    private AdvancementSystem() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(AdvancementSystem::onDeath);
    }

    /** 授予某个成就（id 为 divinebeast 命名空间下的路径）。 */
    public static void award(ServerPlayer player, String id) {
        if (player.getServer() == null) {
            return;
        }
        Advancement advancement = player.getServer().getAdvancements()
                .getAdvancement(new ResourceLocation("divinebeast", id));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "impossible");
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getEntity() instanceof PillarGod) {
            award(player, "pillar_god");
        } else if (event.getEntity() instanceof BlackHoleBoss) {
            award(player, "black_hole");
        } else if (event.getEntity() instanceof TranscenderBoss) {
            award(player, "transcender");
        } else if (event.getEntity() instanceof SupremeBoss) {
            award(player, "supreme");
        }
    }
}
