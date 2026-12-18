package com.bishwajeet.tradestream.analytics;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.bishwajeet.tradestream.domain.Tick;

/** Session volume-weighted average price per symbol: sum(price * volume) / sum(volume). */
public class VwapCalculator {

    private final Map<String, Accumulator> accumulators = new ConcurrentHashMap<>();

    public void onTick(Tick tick) {
        if (tick.volume() == 0) {
            return;
        }
        accumulators.compute(tick.symbol(), (symbol, acc) -> {
            Accumulator a = acc == null ? new Accumulator(BigDecimal.ZERO, 0) : acc;
            return new Accumulator(a.notional.add(tick.price().multiply(BigDecimal.valueOf(tick.volume()))),
                    a.volume + tick.volume());
        });
    }

    public Optional<BigDecimal> vwap(String symbol) {
        Accumulator a = accumulators.get(symbol);
        if (a == null || a.volume == 0) {
            return Optional.empty();
        }
        return Optional.of(a.notional.divide(BigDecimal.valueOf(a.volume), MathContext.DECIMAL64)
                .setScale(4, RoundingMode.HALF_EVEN));
    }

    private record Accumulator(BigDecimal notional, long volume) {
    }
}
