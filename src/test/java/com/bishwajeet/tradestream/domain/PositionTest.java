package com.bishwajeet.tradestream.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PositionTest {

    private final Position position = new Position("AAPL");

    @Test
    void addingToALongReweightsTheAverageCost() {
        position.apply(Side.BUY, 100, new BigDecimal("10.00"));
        position.apply(Side.BUY, 100, new BigDecimal("12.00"));

        assertThat(position.getQuantity()).isEqualTo(200);
        assertThat(position.getAverageCost()).isEqualByComparingTo("11.00");
        assertThat(position.getRealizedPnl()).isEqualByComparingTo("0");
    }

    @Test
    void partialSellRealisesPnlAtAverageCost() {
        position.apply(Side.BUY, 200, new BigDecimal("11.00"));
        position.apply(Side.SELL, 50, new BigDecimal("15.00"));

        assertThat(position.getQuantity()).isEqualTo(150);
        assertThat(position.getRealizedPnl()).isEqualByComparingTo("200.00");   // 50 * (15 - 11)
        assertThat(position.getAverageCost()).isEqualByComparingTo("11.00");    // unchanged
        assertThat(position.unrealizedPnl(new BigDecimal("13.00"))).isEqualByComparingTo("300.00");
    }

    @Test
    void closingFlatResetsAverageCost() {
        position.apply(Side.BUY, 10, new BigDecimal("100"));
        position.apply(Side.SELL, 10, new BigDecimal("90"));

        assertThat(position.getQuantity()).isZero();
        assertThat(position.getRealizedPnl()).isEqualByComparingTo("-100");
        assertThat(position.getAverageCost()).isEqualByComparingTo("0");
        assertThat(position.unrealizedPnl(new BigDecimal("500"))).isEqualByComparingTo("0");
    }

    @Test
    void sellingThroughZeroOpensAShortAtTheTradePrice() {
        position.apply(Side.BUY, 10, new BigDecimal("100"));
        position.apply(Side.SELL, 25, new BigDecimal("110"));

        assertThat(position.getQuantity()).isEqualTo(-15);
        assertThat(position.getRealizedPnl()).isEqualByComparingTo("100");     // 10 * (110 - 100)
        assertThat(position.getAverageCost()).isEqualByComparingTo("110");
        // short 15 @110, price falls to 100 -> +150
        assertThat(position.unrealizedPnl(new BigDecimal("100"))).isEqualByComparingTo("150");
    }

    @Test
    void coveringAShortRealisesPnl() {
        position.apply(Side.SELL, 20, new BigDecimal("50"));
        position.apply(Side.BUY, 20, new BigDecimal("45"));

        assertThat(position.getRealizedPnl()).isEqualByComparingTo("100");     // 20 * (50 - 45)
        assertThat(position.getQuantity()).isZero();
    }

    @Test
    void rejectsNonPositiveQuantity() {
        assertThatThrownBy(() -> position.apply(Side.BUY, 0, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
