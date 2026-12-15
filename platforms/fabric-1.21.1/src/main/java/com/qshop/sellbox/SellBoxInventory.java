package com.qshop.sellbox;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** One inventory backs vanilla menus/hoppers and the Fabric Transfer API view. */
public final class SellBoxInventory extends SimpleContainer {
    static final int SIZE = 27;
    private final Runnable dirty;
    private boolean loading;

    SellBoxInventory(Runnable dirty) {
        super(SIZE);
        this.dirty = dirty;
    }

    @Override public void setChanged() {
        super.setChanged();
        if (!loading && dirty != null) dirty.run();
    }

    CompoundTag writeNbt(HolderLookup.Provider registries) {
        NonNullList<ItemStack> content = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; i++) content.set(i, getItem(i));
        CompoundTag tag = new CompoundTag();
        tag.putInt("Size", SIZE);
        return ContainerHelper.saveAllItems(tag, content, registries);
    }

    void readNbt(CompoundTag tag, HolderLookup.Provider registries) {
        NonNullList<ItemStack> content = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, content, registries);
        loading = true;
        try {
            for (int i = 0; i < SIZE; i++) setItem(i, content.get(i));
        } finally {
            loading = false;
        }
    }
}
