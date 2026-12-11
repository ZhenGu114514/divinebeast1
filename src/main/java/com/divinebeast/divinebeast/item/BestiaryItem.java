package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.boss.BossArenaData;
import com.divinebeast.divinebeast.skill.FactionSystem;
import com.divinebeast.divinebeast.skill.SkillSystem;
import com.divinebeast.divinebeast.world.EraData;
import com.divinebeast.divinebeast.world.EraSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 第 7 批：BOSS 图鉴 / 世界状态一览（右键在聊天栏打印进度）。 */
public class BestiaryItem extends Item {

    public BestiaryItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)
                || serverPlayer.getServer() == null) {
            return InteractionResultHolder.success(stack);
        }
        serverPlayer.sendSystemMessage(Component.translatable("divinebeast.bestiary.header")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        printBoss(serverPlayer, Level.OVERWORLD, "entity.divinebeast.self_boss");
        printBoss(serverPlayer, Level.NETHER, "entity.divinebeast.beast_boss");
        printBoss(serverPlayer, Level.END, "entity.divinebeast.he_boss");
        int era = EraSystem.era(serverPlayer);
        int progress = EraSystem.progress(serverPlayer);
        serverPlayer.sendSystemMessage(Component.translatable("divinebeast.bestiary.era",
                Component.translatable("divinebeast.era." + era), progress));
        serverPlayer.sendSystemMessage(Component.translatable("divinebeast.bestiary.points",
                SkillSystem.pointsOf(serverPlayer)));
        serverPlayer.sendSystemMessage(Component.translatable("divinebeast.bestiary.rep",
                FactionSystem.rep(serverPlayer, FactionSystem.MYTH),
                FactionSystem.rep(serverPlayer, FactionSystem.MACHINE),
                FactionSystem.rep(serverPlayer, FactionSystem.ALIEN)));
        serverPlayer.sendSystemMessage(Component.translatable("divinebeast.bestiary.jumps",
                serverPlayer.getPersistentData().getInt("divinebeast.time_jumps"),
                com.divinebeast.divinebeast.world.TimeMachineSystem.MAX_JUMPS));
        serverPlayer.sendSystemMessage(Component.translatable("divinebeast.bestiary.gaze",
                Component.translatable(SkillSystem.hasGaze(serverPlayer)
                        ? "divinebeast.bestiary.gaze_yes" : "divinebeast.bestiary.gaze_no")));
        return InteractionResultHolder.success(stack);
    }

    private static void printBoss(ServerPlayer player, ResourceKey<Level> key, String nameKey) {
        ServerLevel target = player.getServer().getLevel(key);
        boolean done = target != null && BossArenaData.of(target).pacified();
        player.sendSystemMessage(Component.translatable("divinebeast.bestiary.boss",
                Component.translatable(nameKey),
                Component.translatable(done ? "divinebeast.bestiary.ok"
                        : "divinebeast.bestiary.no")));
    }
}
