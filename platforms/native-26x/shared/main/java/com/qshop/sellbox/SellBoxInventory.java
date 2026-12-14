package com.qshop.sellbox;

import net.minecraft.core.NonNullList;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** One inventory backs vanilla menus/hoppers and the loader-specific transfer adapter. */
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

    void write(ValueOutput output) {
        NonNullList<ItemStack> content = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; i++) content.set(i, getItem(i));
        output.putInt("Size", SIZE);
        ContainerHelper.saveAllItems(output, content);
    }

    void read(ValueInput input) {
        NonNullList<ItemStack> content = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, content);
        loading = true;
        try {
            for (int i = 0; i < SIZE; i++) setItem(i, content.get(i));
        } finally {
            loading = false;
        }
    }
}
