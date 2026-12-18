package com.bishwajeet.tradestream.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** One price update for one instrument. */
public record Tick(String symbol, BigDecimal price, long volume, Instant timestamp) {

    public Tick {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required");
        }
        if (price == null || price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }
        if (volume < 0) {
            throw new IllegalArgumentException("volume must not be negative");
        }
    }
}
