package com.qshop.sellbox;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

public final class SellBoxBlockEntity extends BlockEntity implements Container {
    public static final int MAX_INTERVAL_TICKS = SellInterval.MAX_TICKS;
    private static final int CLOSE_SALE_DELAY_TICKS = 2;

    private final SellBoxInventory items = new SellBoxInventory(this::setChanged);
    private final Storage<ItemVariant> sidedStorage = ContainerStorage.of(items, null);
    @Nullable
    private UUID owner;
    private String ownerName = "";
    private SellMode sellMode = SellMode.INTERVAL;
    private int saleIntervalTicks = SellInterval.DEFAULT_TICKS;
    private boolean actionBarNotifications = true;
    private boolean chatNotifications = true;
    private boolean onlyOwnerCanOpen;
    private long nextSaleTick = -1L;
    private long pendingCloseSaleTick = -1L;
    private boolean powered = false;
    private boolean saleSettlementSuspended;

    public SellBoxBlockEntity(BlockPos pos, BlockState state) {
        super(SellBoxMod.SELL_BOX_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SellBoxBlockEntity box) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        // 每 tick 记录红石状态（Jade 面板直接读字段），被充能时跳过本 tick，倒计时停在原地。
        box.powered = level.hasNeighborSignal(pos);
        if (box.powered) return;
        long now = serverLevel.getGameTime();
        if (box.pendingCloseSaleTick >= 0L && now >= box.pendingCloseSaleTick) {
            box.pendingCloseSaleTick = -1L;
            if (box.sellMode == SellMode.CLOSED_GUI) {
                SellBoxSaleService.sellContents(box);
            }
        }
        if (box.sellMode != SellMode.INTERVAL) return;
        if (box.nextSaleTick < 0L) {
            box.nextSaleTick = now + box.saleIntervalTicks;
            return;
        }
        if (now >= box.nextSaleTick) {
            box.nextSaleTick = now + box.saleIntervalTicks;
            SellBoxSaleService.sellContents(box);
        }
    }

    public SellBoxInventory items() { return items; }
    public Storage<ItemVariant> storage() { return sidedStorage; }
    @Override public int getContainerSize() { return items.getContainerSize(); }
    @Override public boolean isEmpty() { return items.isEmpty(); }
    @Override public ItemStack getItem(int slot) { return items.getItem(slot); }
    @Override public ItemStack removeItem(int slot, int count) { return items.removeItem(slot, count); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return items.removeItemNoUpdate(slot); }
    @Override public void setItem(int slot, ItemStack stack) { items.setItem(slot, stack); }
    @Override public void clearContent() { items.clearContent(); }
    boolean isSaleSettlementSuspended() { return saleSettlementSuspended; }
    void suspendSaleSettlement() {
        saleSettlementSuspended = true;
        setChanged();
    }
    @Nullable public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public SellMode sellMode() { return sellMode; }
    public int saleIntervalTicks() { return saleIntervalTicks; }
    public boolean powered() { return powered; }
    public long nextSaleTick() { return nextSaleTick; }
    public long getGameTime() { return level == null ? -1L : level.getGameTime(); }
    public boolean showActionBarNotification() { return actionBarNotifications; }
    public boolean showChatNotification() { return chatNotifications; }
    public boolean onlyOwnerCanOpen() { return onlyOwnerCanOpen; }

    public boolean canEditOwner(Player player) {
        return SellBoxPolicy.mayEdit(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER), owner, player.getUUID());
    }

    public boolean canOpen(Player player) {
        return SellBoxPolicy.mayOpen(onlyOwnerCanOpen, owner, player.getUUID());
    }

    public void setOwner(UUID uuid, String name) {
        owner = uuid;
        ownerName = name == null ? "" : name;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void setSettings(SellMode mode, int intervalTicks,
                            boolean showActionBarNotification, boolean showChatNotification,
                            boolean onlyOwnerCanOpen) {
        SellMode nextMode = mode == null ? SellMode.INTERVAL : mode;
        int nextInterval = SellInterval.clamp(intervalTicks);
        if (sellMode == nextMode && saleIntervalTicks == nextInterval
                && actionBarNotifications == showActionBarNotification
                && chatNotifications == showChatNotification && this.onlyOwnerCanOpen == onlyOwnerCanOpen) {
            return; // Viewing an unchanged screen must not restart the running cadence.
        }
        sellMode = nextMode;
        saleIntervalTicks = nextInterval;
        actionBarNotifications = showActionBarNotification;
        chatNotifications = showChatNotification;
        this.onlyOwnerCanOpen = onlyOwnerCanOpen;
        if (sellMode != SellMode.CLOSED_GUI) pendingCloseSaleTick = -1L;
        nextSaleTick = level == null ? -1L : level.getGameTime() + saleIntervalTicks;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void onMenuClosed() {
        if (sellMode == SellMode.CLOSED_GUI && level instanceof ServerLevel serverLevel) {
            pendingCloseSaleTick = serverLevel.getGameTime() + CLOSE_SALE_DELAY_TICKS;
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null && player.level() == level && !isRemoved() && level.getBlockEntity(worldPosition) == this && level.getBlockState(worldPosition).is(SellBoxMod.SELL_BOX)
                && player.distanceToSqr(worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64D;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.write(output.child("inventory"));
        if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
        output.putString("ownerName", ownerName);
        output.putInt("sellMode", sellMode.ordinal());
        output.putInt("saleIntervalTicks", saleIntervalTicks);
        output.putBoolean("showActionBarNotification", actionBarNotifications);
        output.putBoolean("showChatNotification", chatNotifications);
        output.putBoolean("onlyOwnerCanOpen", onlyOwnerCanOpen);
        if (saleSettlementSuspended) output.putBoolean("saleSettlementSuspended", true);
        if (nextSaleTick >= 0L) output.putLong("nextSaleTick", nextSaleTick);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.read(input.childOrEmpty("inventory"));
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = input.getStringOr("ownerName", "");
        sellMode = SellMode.fromId(input.getIntOr("sellMode", 0));
        saleIntervalTicks = SellInterval.clamp(input.getLongOr("saleIntervalTicks", SellInterval.DEFAULT_TICKS));
        actionBarNotifications = input.getBooleanOr("showActionBarNotification", true);
        chatNotifications = input.getBooleanOr("showChatNotification", true);
        onlyOwnerCanOpen = input.getBooleanOr("onlyOwnerCanOpen", false);
        saleSettlementSuspended = input.getBooleanOr("saleSettlementSuspended", false);
        nextSaleTick = input.getLongOr("nextSaleTick", -1L);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            for (int slot = 0; slot < items.getContainerSize(); slot++) {
                var stack = items.removeItemNoUpdate(slot);
                if (!stack.isEmpty())
                    net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }
}
