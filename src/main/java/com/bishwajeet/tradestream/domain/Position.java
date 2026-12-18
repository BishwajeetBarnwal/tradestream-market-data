package com.bishwajeet.tradestream.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Net position in one instrument using average-cost accounting.
 * <ul>
 *   <li>Adding in the same direction re-weights the average cost.</li>
 *   <li>Reducing realises P&amp;L on the closed quantity at the average cost.</li>
 *   <li>Crossing through zero closes the old side and opens the rest at the trade price.</li>
 * </ul>
 * Not thread-safe on its own; PositionBook serialises updates per symbol.
 */
public final class Position {

    private static final MathContext MC = MathContext.DECIMAL64;
    private static final int SCALE = 4;

    private final String symbol;
    private long quantity;               // positive = long, negative = short
    private BigDecimal averageCost = BigDecimal.ZERO;
    private BigDecimal realizedPnl = BigDecimal.ZERO;

    public Position(String symbol) {
        this.symbol = symbol;
    }

    public void apply(Side side, long qty, BigDecimal price) {
        if (qty <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        long signed = side.sign() * qty;

        if (quantity == 0 || Long.signum(quantity) == Long.signum(signed)) {
            // opening or adding
            BigDecimal existing = averageCost.multiply(BigDecimal.valueOf(Math.abs(quantity)));
            BigDecimal added = price.multiply(BigDecimal.valueOf(qty));
            long newAbs = Math.abs(quantity) + qty;
            averageCost = existing.add(added).divide(BigDecimal.valueOf(newAbs), MC).setScale(SCALE, RoundingMode.HALF_EVEN);
            quantity += signed;
            return;
        }

        // reducing, closing or flipping
        long closing = Math.min(qty, Math.abs(quantity));
        BigDecimal perUnit = price.subtract(averageCost).multiply(BigDecimal.valueOf(Long.signum(quantity)));
        realizedPnl = realizedPnl.add(perUnit.multiply(BigDecimal.valueOf(closing))).setScale(SCALE, RoundingMode.HALF_EVEN);

        long before = quantity;
        quantity += signed;
        if (quantity == 0) {
            averageCost = BigDecimal.ZERO;
        } else if (Long.signum(quantity) != Long.signum(before)) {
            averageCost = price.setScale(SCALE, RoundingMode.HALF_EVEN);
        }
    }

    public BigDecimal unrealizedPnl(BigDecimal markPrice) {
        if (quantity == 0 || markPrice == null) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        return markPrice.subtract(averageCost).multiply(BigDecimal.valueOf(quantity))
                .setScale(SCALE, RoundingMode.HALF_EVEN);
    }

    public String getSymbol() {
        return symbol;
    }

    public long getQuantity() {
        return quantity;
    }

    public BigDecimal getAverageCost() {
        return averageCost;
    }

    public BigDecimal getRealizedPnl() {
        return realizedPnl;
    }
}
