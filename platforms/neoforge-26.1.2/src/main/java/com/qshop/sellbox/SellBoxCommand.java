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
        dispatcher.register(Commands.literal("sellbox")
                .requires(source -> !SellBoxConfig.commandRequiresPermission()
                        || source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .executes(context -> {
                    CommandSourceStack source = context.getSource();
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
