package com.bishwajeet.tradestream.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** Emitted when the short moving average crosses the long one. */
public record Signal(String symbol, Side side, BigDecimal shortAverage, BigDecimal longAverage,
                     BigDecimal price, Instant timestamp) {
}
