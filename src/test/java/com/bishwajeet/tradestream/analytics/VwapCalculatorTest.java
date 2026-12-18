package com.bishwajeet.tradestream.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.bishwajeet.tradestream.domain.Tick;

class VwapCalculatorTest {

    @Test
    void weightsPriceByVolume() {
        VwapCalculator vwap = new VwapCalculator();
        vwap.onTick(new Tick("JPM", new BigDecimal("100"), 100, Instant.now()));
        vwap.onTick(new Tick("JPM", new BigDecimal("110"), 300, Instant.now()));

        // (100*100 + 110*300) / 400 = 107.5
        assertThat(vwap.vwap("JPM")).hasValueSatisfying(v -> assertThat(v).isEqualByComparingTo("107.5"));
    }

    @Test
    void zeroVolumeTicksAreIgnored() {
        VwapCalculator vwap = new VwapCalculator();
        vwap.onTick(new Tick("JPM", new BigDecimal("100"), 0, Instant.now()));

        assertThat(vwap.vwap("JPM")).isEmpty();
    }
}
