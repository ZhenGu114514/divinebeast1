package com.divinebeast.divinebeast.boss;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;

/**
 * 竞技场控制命令（默认关闭，用一次传送器或命令即可为本世界开启）：
 *
 * <pre>
 *   /divinebeast arena on      为本世界开启竞技场自动逻辑（并立即为三维度选址）
 *   /divinebeast arena off     关闭（靠近场地不做任何事）
 *   /divinebeast arena status  查看开关与三维度选址坐标
 *   /divinebeast arena locate  只打印三维度选址坐标
 * </pre>
 *
 * <p>开关存在世界存档里（主世界的 BossArenaData），重进世界/重启后保持。
 */
public final class ArenaCommand {

    private ArenaCommand() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(ArenaCommand::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("divinebeast")
                .then(Commands.literal("arena")
                        .then(Commands.literal("on")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> setEnabled(context, true)))
                        .then(Commands.literal("off")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> setEnabled(context, false)))
                        .then(Commands.literal("status")
                                .executes(ArenaCommand::status))
                        .then(Commands.literal("locate")
                                .executes(ArenaCommand::locate))));
    }

    private static int setEnabled(CommandContext<CommandSourceStack> context, boolean enabled) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        BossArena.setAutomationEnabled(server.overworld(), enabled);
        if (enabled) {
            // 立即为三个维度选址，这样罗盘 HUD 与 /locate 马上有坐标
            forEachBossLevel(server, level -> BossArena.ensureSite(level, BossArenaData.of(level)));
            source.sendSuccess(() -> Component.translatable("command.divinebeast.arena.on"), false);
        } else {
            source.sendSuccess(() -> Component.translatable("command.divinebeast.arena.off"), false);
        }
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        boolean enabled = BossArena.automationEnabled(server.overworld());
        source.sendSuccess(() -> Component.translatable("command.divinebeast.arena.status",
                Component.translatable(enabled
                        ? "command.divinebeast.arena.enabled"
                        : "command.divinebeast.arena.disabled")), false);
        return locateSites(source);
    }

    private static int locate(CommandContext<CommandSourceStack> context) {
        return locateSites(context.getSource());
    }

    private static int locateSites(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        forEachBossLevel(server, level -> {
            BossArenaData data = BossArenaData.of(level);
            String dim = level.dimension().location().toString();
            if (data.isChosen()) {
                int x = data.siteX();
                int z = data.siteZ();
                source.sendSuccess(() -> Component.translatable("command.divinebeast.arena.site",
                        dim, x, z), false);
            } else {
                source.sendSuccess(() -> Component.translatable("command.divinebeast.arena.not_chosen",
                        dim), false);
            }
        });
        return 1;
    }

    private static void forEachBossLevel(MinecraftServer server,
                                         java.util.function.Consumer<ServerLevel> action) {
        ServerLevel overworld = server.getLevel(net.minecraft.world.level.Level.OVERWORLD);
        ServerLevel nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
        ServerLevel end = server.getLevel(net.minecraft.world.level.Level.END);
        if (overworld != null) {
            action.accept(overworld);
        }
        if (nether != null) {
            action.accept(nether);
        }
        if (end != null) {
            action.accept(end);
        }
    }
}
