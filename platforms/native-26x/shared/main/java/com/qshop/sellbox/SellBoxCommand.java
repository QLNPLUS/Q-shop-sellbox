package com.qshop.sellbox;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.SimpleMenuProvider;

/** Registers /sellbox, which opens a virtual sell container for the executing player. */
public final class SellBoxCommand {
    private SellBoxCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // 26.4 serializes the command tree; a dynamic config lambda cannot be a wire predicate.
        // Always check the live server config at execution, including after a config reload.
        dispatcher.register(Commands.literal("sellbox")
                .executes(context -> {
                    CommandSourceStack source = context.getSource();
                    if (SellBoxConfig.commandRequiresPermission()
                            && !source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                        source.sendFailure(Component.translatableWithFallback(
                                "commands.generic.permission", "You do not have permission to use this command."));
                        return 0;
                    }
                    if (!(source.getEntity() instanceof ServerPlayer player)) {
                        source.sendFailure(Component.translatable(
                                "qshop_sellbox.message.player_required"));
                        return 0;
                    }
                    player.openMenu(new SimpleMenuProvider(
                            (containerId, inventory, p) -> new SellBoxCommandMenu(containerId, inventory),
                            Component.translatable("container.qshop_sellbox.sell_command")));
                    SellBoxNetwork.sendPrices(player);
                    return 1;
                }));
    }
}
