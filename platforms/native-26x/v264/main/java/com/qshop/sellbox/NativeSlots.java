package com.qshop.sellbox;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

final class NativeSlots {
    private NativeSlots() {}

    static Slot container(Container inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y, Slot.Section.CONTAINER);
    }

    static Slot backpack(Container inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y, Slot.Section.INVENTORY);
    }

    static Slot hotbar(Container inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y, Slot.Section.HOTBAR);
    }
}
