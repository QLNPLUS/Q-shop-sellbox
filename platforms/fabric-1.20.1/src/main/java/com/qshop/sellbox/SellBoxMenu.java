package com.qshop.sellbox;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public final class SellBoxMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final SellBoxInventory handler;
    private final MarketGuard guard;
    private UUID owner;
    private String ownerName = "";
    private SellMode sellMode = SellMode.INTERVAL;
    private int saleIntervalTicks = SellInterval.DEFAULT_TICKS;
    private boolean showActionBarNotification = true;
    private boolean showChatNotification = true;
    private boolean onlyOwnerCanOpen;

    public SellBoxMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, readClientData(inventory, data));
    }

    private static ClientData readClientData(Inventory inventory, FriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof SellBoxBlockEntity box) {
            return new ClientData(pos, box.items());
        }
        return new ClientData(pos, new SellBoxInventory(() -> {}));
    }

    private SellBoxMenu(int id, Inventory inventory, ClientData data) {
        this(id, inventory, data.pos(), data.handler());
    }

    public SellBoxMenu(int id, Inventory inventory, SellBoxBlockEntity box) {
        this(id, inventory, box.getBlockPos(), box.items());
        this.owner = box.owner();
        this.ownerName = box.ownerName();
        this.sellMode = box.sellMode();
        this.saleIntervalTicks = box.saleIntervalTicks();
        this.showActionBarNotification = box.showActionBarNotification();
        this.showChatNotification = box.showChatNotification();
        this.onlyOwnerCanOpen = box.onlyOwnerCanOpen();
    }

    private SellBoxMenu(int id, Inventory inventory, BlockPos pos, SellBoxInventory handler) {
        super(SellBoxMod.SELL_BOX_MENU, id);
        this.pos = pos;
        this.handler = handler;
        guard = inventory.player instanceof net.minecraft.server.level.ServerPlayer player ? new MarketGuard(player) : null;
        if (guard != null) guard.observe(handler);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(handler, col + row * 9,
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
        return sellMode == SellMode.CLOSED_GUI && guard != null && !guard.matches(handler);
    }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (guard != null) guard.observe(handler);
    }

    public BlockPos pos() { return pos; }
    public boolean matches(SellBoxBlockEntity box) { return pos.equals(box.getBlockPos()) && handler == box.items(); }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public SellMode sellMode() { return sellMode; }
    public int saleIntervalTicks() { return saleIntervalTicks; }
    public boolean showActionBarNotification() { return showActionBarNotification; }
    public boolean showChatNotification() { return showChatNotification; }
    public boolean onlyOwnerCanOpen() { return onlyOwnerCanOpen; }
    public void setOwnerData(UUID owner, String ownerName) {
        this.owner = owner;
        this.ownerName = ownerName == null ? "" : ownerName;
    }

    public void setSettingsData(SellMode mode, int intervalTicks,
                                boolean showActionBarNotification, boolean showChatNotification,
                                boolean onlyOwnerCanOpen) {
        this.sellMode = mode == null ? SellMode.INTERVAL : mode;
        this.saleIntervalTicks = SellInterval.clamp(intervalTicks);
        this.showActionBarNotification = showActionBarNotification;
        this.showChatNotification = showChatNotification;
        this.onlyOwnerCanOpen = onlyOwnerCanOpen;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof SellBoxBlockEntity box
                && matches(box) && box.stillValid(player) && box.canOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack empty = ItemStack.EMPTY;
        if (index < 0 || index >= slots.size()) return empty;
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
        if (!player.level().isClientSide
                && player.level().getBlockEntity(pos) instanceof SellBoxBlockEntity box && matches(box)) {
            box.onMenuClosed(guard);
        }
        super.removed(player);
    }

    private record ClientData(BlockPos pos, SellBoxInventory handler) {}
}
