package com.qshop.sellbox;

import java.util.UUID;

/** Loader-neutral ownership and rule precedence; adapters resolve operators and native item/NBT. */
final class SellBoxPolicy {
    private SellBoxPolicy() {}

    static boolean mayEdit(boolean operator, UUID owner, UUID player) {
        return operator || (owner != null && owner.equals(player));
    }

    static boolean mayOpen(boolean ownerOnly, UUID owner, UUID player) {
        return !ownerOnly || owner == null || owner.equals(player);
    }

    static boolean matchesItem(String filter, String itemId) {
        return "*".equals(filter) || filter.equals(itemId);
    }

    static int compareRule(boolean preferScript, boolean leftScript, int leftSpecificity,
                           boolean rightScript, int rightSpecificity) {
        if (preferScript && leftScript != rightScript) return leftScript ? 1 : -1;
        return Integer.compare(leftSpecificity, rightSpecificity);
    }
}
