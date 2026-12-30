package com.qshop.sellbox;

import com.qshop.api.CurrencyMath;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** All prices are per individual item, never per stack or per group. */
public record PriceQuote(double price, String currency, String marketId, double originalPrice,
                         int remaining, long revision, boolean stale) {
    public PriceQuote(double price, String currency) {
        this(price, currency, "", price, Integer.MAX_VALUE, 0, false);
    }

    public boolean market() { return !marketId.isEmpty(); }

    PriceQuote outdated() {
        return new PriceQuote(price, currency, marketId, originalPrice, remaining, revision, true);
    }

    /** Compare the two payable unit prices, including the currency precision, floor and noise. */
    public BigDecimal percentChange() {
        if (!market() || !(originalPrice > 0) || !(price > 0)) return BigDecimal.ZERO;
        var base = BigDecimal.valueOf(originalPrice);
        return BigDecimal.valueOf(price).subtract(base).movePointRight(2)
                .divide(base, 2, RoundingMode.HALF_UP).stripTrailingZeros();
    }

    public String formattedPrice() { return CurrencyMath.formatNumber(price); }
    public String formattedPrice(int decimals) { return CurrencyMath.formatNumber(price, decimals); }
}
