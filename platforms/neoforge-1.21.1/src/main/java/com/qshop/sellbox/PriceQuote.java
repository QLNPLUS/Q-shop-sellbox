package com.qshop.sellbox;

import com.qshop.api.CurrencyMath;

/** A fixed price is per item. A bound market pays this amount per complete bundle. */
public record PriceQuote(double price, String currency, String marketId, int bundleSize,
                         int remaining, long revision, int available, int batch, double proceeds) {
    public PriceQuote(double price, String currency) {
        this(price, currency, "", 1, Integer.MAX_VALUE, 0, -1, 0, 0);
    }

    public boolean market() { return !marketId.isEmpty(); }

    public PriceQuote preview(int full, int count, double gain) {
        return new PriceQuote(price, currency, marketId, bundleSize, remaining, revision, full, count, gain);
    }

    public String formattedPrice() { return CurrencyMath.formatNumber(price); }
    public String formattedPrice(int decimals) { return CurrencyMath.formatNumber(price, decimals); }
}
