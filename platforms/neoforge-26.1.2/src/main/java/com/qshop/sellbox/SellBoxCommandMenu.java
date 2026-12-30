package com.qshop.sellbox;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Virtual sell container opened by /sellbox. It has no block, no owner page and no
 * interval settings: the 27 slots are temporary, and the contents are settled when it closes.
 */
public final class SellBoxCommandMenu extends AbstractContainerMenu {
    static final class TemporaryItems extends ItemStackHandler {
        final MarketGuard guard;
        TemporaryItems(Player player) {
            super(27);
            guard = player instanceof ServerPlayer server ? new MarketGuard(server) : null;
        }
        @Override protected void onContentsChanged(int slot) {
            if (guard != null) guard.observe(this);
        }
    }
    private final TemporaryItems items;

    /** Client-side factory constructor; the slot contents arrive through the vanilla container sync. */
    public SellBoxCommandMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory);
    }

    public SellBoxCommandMenu(int id, Inventory inventory) {
        super(SellBoxMod.SELL_BOX_COMMAND_MENU.get(), id);
        this.items = new TemporaryItems(inventory.player);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new SlotItemHandler(items, col + row * 9,
                        8 + col * 18, 18 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9,
                        8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
    }

    boolean staleQuote() {
        return items.guard != null && !items.guard.matches(items);
    }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (items.guard != null) items.guard.observe(items);
    }

    @Override
    public boolean stillValid(Player player) {
        // Close (and settle) when the player dies; otherwise the virtual menu stays valid.
        return player.isAlive();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack empty = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return empty;
        ItemStack original = slot.getItem();
        ItemStack copy = original.copy();
        if (index < 27) {
            if (!moveItemStackTo(original, 27, slots.size(), true)) return empty;
        } else if (!moveItemStackTo(original, 0, 27, false)) {
            return empty;
        }
        if (original.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public void removed(Player player) {
        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            settle(serverPlayer);
        }
        super.removed(player);
    }

    /** Settles the temporary slots once; later calls are no-ops because the slots are cleared. */
    public void settle(ServerPlayer player) {
        SellBoxSaleService.sellContents(player, items);
    }
}
