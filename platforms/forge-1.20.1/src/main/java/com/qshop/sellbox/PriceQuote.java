package com.qshop.sellbox;

import com.qshop.api.CurrencyMath;

public record PriceQuote(double price, String currency) {
    public String formattedPrice() {
        return CurrencyMath.formatNumber(price);
    }

    public String formattedPrice(int decimals) {
        return CurrencyMath.formatNumber(price, decimals);
    }
}
