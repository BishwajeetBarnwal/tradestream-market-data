package com.bishwajeet.tradestream.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bishwajeet.tradestream.domain.Side;
import com.bishwajeet.tradestream.domain.Signal;
import com.bishwajeet.tradestream.domain.Tick;

class MovingAverageCrossoverTest {

    private final MovingAverageCrossover strategy = new MovingAverageCrossover(2, 4);

    private List<Signal> feed(String symbol, double... prices) {
        List<Signal> signals = new ArrayList<>();
        for (double p : prices) {
            strategy.onTick(new Tick(symbol, BigDecimal.valueOf(p), 1, Instant.now())).ifPresent(signals::add);
        }
        return signals;
    }

    @Test
    void noSignalUntilTheLongWindowIsFullAndABaselineExists() {
        assertThat(feed("AAPL", 10, 10, 10)).isEmpty();
        // window full, short below long -> baseline only, no signal yet
        assertThat(feed("AAPL", 9)).isEmpty();
    }

    @Test
    void buyWhenShortAverageCrossesAbove() {
        feed("AAPL", 10, 10, 9, 9);                 // short 9.0 < long 9.5 -> baseline "below"
        List<Signal> signals = feed("AAPL", 12, 13); // short rises above long

        assertThat(signals).hasSize(1);
        assertThat(signals.get(0).side()).isEqualTo(Side.BUY);
        assertThat(signals.get(0).shortAverage()).isGreaterThan(signals.get(0).longAverage());
    }

    @Test
    void sellWhenShortAverageCrossesBelow() {
        feed("MSFT", 10, 10, 11, 12);                // short above long -> baseline "above"
        List<Signal> signals = feed("MSFT", 8, 7);

        assertThat(signals).extracting(Signal::side).containsExactly(Side.SELL);
    }

    @Test
    void symbolsAreIndependent() {
        feed("AAPL", 10, 10, 9, 9);
        assertThat(feed("MSFT", 12, 13)).isEmpty();
    }

    @Test
    void invalidWindowsAreRejected() {
        assertThatThrownBy(() -> new MovingAverageCrossover(5, 5)).isInstanceOf(IllegalArgumentException.class);
    }
}
