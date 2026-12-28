package com.qshop.sellbox;

import static com.qshop.sellbox.SellBoxCredit.Status.*;

public final class SellBoxCreditSmokeTest {
    private SellBoxCreditSmokeTest() {}

    public static void main(String[] args) {
        MarketTermsSmokeTest.run();
        run();
    }

    public static void run() {
        Ledger valid = new Ledger(10, 21, false, false);
        expect(SellBoxCredit.settle(valid, 21, 2).status() == CREDITED && valid.value == 31, "exact credit");
        Ledger missing = new Ledger(0, 0, false, false);
        expect(SellBoxCredit.settle(missing, 21, 2).status() == REJECTED && missing.value == 0 && missing.writes == 1, "missing wallet");
        Ledger unchanged = new Ledger(10, 0, false, false);
        expect(SellBoxCredit.settle(unchanged, 21, 2).status() == REJECTED && unchanged.value == 10, "failed write");
        Ledger partial = new Ledger(10, 5, false, false);
        expect(SellBoxCredit.settle(partial, 21, 2).status() == REJECTED && partial.value == 10, "definite partial restored");
        Ledger failedRestore = new Ledger(10, 5, false, true);
        expect(SellBoxCredit.settle(failedRestore, 21, 2).status() == UNCONFIRMED && failedRestore.value == 15, "partial cannot be confirmed");
        Ledger writeThenThrow = new Ledger(10, 21, true, false);
        expect(SellBoxCredit.settle(writeThenThrow, 21, 2).status() == CREDITED && writeThenThrow.value == 31, "error after full write");
        Ledger huge = new Ledger(1.0e30, 21, false, false);
        expect(SellBoxCredit.settle(huge, 21, 2).status() == REJECTED && huge.writes == 0, "unrepresentable credit");
        Ledger fractional = new Ledger(0.1D, 0.2D, false, false);
        expect(SellBoxCredit.settle(fractional, 0.2D, 2).status() == CREDITED && fractional.value == 0.3D, "exact fractional credit");
        expect(Double.isNaN(SellBoxCredit.exactSum(0D, 0.001D, 2)), "dust is not settlement");
        SellBoxCredit.Wallet optimistic = new SellBoxCredit.Wallet() {
            public double balance() { return 10D; }
            public double deposit(double amount) { return 31D; }
            public double restore(double amount) { throw new AssertionError("no partial delta to restore"); }
        };
        expect(SellBoxCredit.settle(optimistic, 21, 2).status() == UNCONFIRMED, "optimistic provider cannot authorize item removal");
        System.out.println("QSHOP_SELLBOX_CREDIT PASS 10");
    }

    private static void expect(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    private static final class Ledger implements SellBoxCredit.Wallet {
        double value;
        final double delta;
        final boolean throwAfter, rejectRestore;
        int writes;
        Ledger(double value, double delta, boolean throwAfter, boolean rejectRestore) {
            this.value = value;
            this.delta = delta;
            this.throwAfter = throwAfter;
            this.rejectRestore = rejectRestore;
        }
        public double balance() { return value; }
        public double deposit(double amount) {
            writes++;
            value = com.qshop.api.CurrencyMath.add(value, delta, 2);
            if (throwAfter) throw new IllegalStateException("write completed before later failure");
            return value;
        }
        public double restore(double balance) {
            if (!rejectRestore) value = balance;
            return value;
        }
    }
}
