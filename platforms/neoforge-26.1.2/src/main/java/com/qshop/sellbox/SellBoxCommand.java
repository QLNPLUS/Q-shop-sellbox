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
                .then(Commands.literal("market")
                        .then(Commands.argument("id", net.minecraft.commands.arguments.IdentifierArgument.id())
                                .then(Commands.literal("acknowledge").executes(ctx -> {
                                    if (!ctx.getSource().permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                                        ctx.getSource().sendFailure(Component.translatable("commands.generic.permission"));
                                        return 0;
                                    }
                                    String id = net.minecraft.commands.arguments.IdentifierArgument.getId(ctx, "id").toString();
                                    if (!MarketFence.acknowledge(id)) {
                                        ctx.getSource().sendFailure(Component.translatable("qshop_sellbox.market.not_paused", id));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                            "qshop_sellbox.market.acknowledged", id), true);
                                    return 1;
                                }))
                                .executes(ctx -> {
                                    if (!ctx.getSource().permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                                        ctx.getSource().sendFailure(Component.translatable("commands.generic.permission"));
                                        return 0;
                                    }
                                    String id = net.minecraft.commands.arguments.IdentifierArgument.getId(ctx, "id").toString();
                                    var state = SellBoxMarkets.state(id);
                                    if (state.isEmpty()) {
                                        ctx.getSource().sendFailure(Component.translatable("qshop_sellbox.market.unknown", id));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(state.toString()), false);
                                    return 1;
                                })))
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
