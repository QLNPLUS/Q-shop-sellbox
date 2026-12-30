package com.qshop.sellbox;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.network.IContainerFactory;

final class NeoMenuAdapter {
    private NeoMenuAdapter() {}

    static BlockBehaviour.Properties wood(BlockBehaviour.Properties properties) {
        return properties.sound(net.minecraft.world.level.block.SoundType.WOOD);
    }

    static MenuType<SellBoxMenu> boxMenu() {
        IContainerFactory<SellBoxMenu> factory =
                (id, inv, buf) -> new SellBoxMenu(id, inv, buf.readBlockPos());
        return new MenuType<>(factory, net.minecraft.world.flag.FeatureFlags.VANILLA_SET);
    }

    static void open(ServerPlayer player, SellBoxBlockEntity box, BlockPos pos) {
        player.openMenu(new MenuProvider() {
            @Override public Component getDisplayName() {
                return Component.translatable("container.qshop_sellbox.sell_box");
            }

            @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player p) {
                return new SellBoxMenu(id, inventory, box);
            }
        }, pos);
    }
}
