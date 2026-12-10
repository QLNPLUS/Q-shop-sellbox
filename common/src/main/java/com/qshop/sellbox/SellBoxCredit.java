package com.qshop.sellbox;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Settlement rules for the synchronous, native QShop wallet contract. */
final class SellBoxCredit {
    private SellBoxCredit() {}

    interface Wallet {
        double balance();
        double deposit(double amount);
        double restore(double balance);
    }

    enum Status { CREDITED, REJECTED, UNCONFIRMED }

    record Receipt(Status status, double before, double after) {}

    static double exactSum(double before, double amount, int decimals) {
        if (!Double.isFinite(before) || before < 0D || !Double.isFinite(amount) || amount <= 0D) {
            return Double.NaN;
        }
        // Match the public QShop decimal contract: 0..4 places, HALF_UP.
        double expected = BigDecimal.valueOf(before).add(BigDecimal.valueOf(amount))
                .setScale(Math.max(0, Math.min(4, decimals)), RoundingMode.HALF_UP).doubleValue();
        if (!Double.isFinite(expected) || expected <= before
                || BigDecimal.valueOf(expected).subtract(BigDecimal.valueOf(before))
                        .compareTo(BigDecimal.valueOf(amount)) != 0) {
            return Double.NaN; // Precision collapse, rounding, or overflow is not a sale.
        }
        return expected;
    }

    static Receipt settle(Wallet wallet, double amount, int decimals) {
        final double before;
        try {
            before = wallet.balance();
        } catch (RuntimeException unavailable) {
            return new Receipt(Status.REJECTED, 0D, 0D); // No mutation attempted.
        }
        double expected = exactSum(before, amount, decimals);
        if (!Double.isFinite(expected)) {
            return new Receipt(Status.REJECTED, before, before);
        }

        double reported = Double.NaN;
        try {
            reported = wallet.deposit(amount);

        } catch (RuntimeException uncertain) {
            // A failure while syncing after a write is not proof that the write failed.
        }

        try {
            double observed = wallet.balance();
            if (observed == expected) return new Receipt(Status.CREDITED, before, expected);
            // A provider's optimistic return is not proof of credit; use the effective balance.
            // If it claims a positive write but the balance disagrees, fence rather than retry.
            if (observed == before && !(reported > before)) {
                return new Receipt(Status.REJECTED, before, before);
            }
            // Restore only a definite partial credit reported by this write. Never overwrite an
            // unrelated balance change or guess when an abnormal return cannot be reconciled.
            if (observed == reported && observed > before && observed < expected
                    && wallet.restore(before) == before && wallet.balance() == before) {
                return new Receipt(Status.REJECTED, before, before);
            }
        } catch (RuntimeException uncertain) {
            // The caller retains stock and stops automatic retries on an unresolved write.
        }
        return new Receipt(Status.UNCONFIRMED, before, reported);
    }
}
