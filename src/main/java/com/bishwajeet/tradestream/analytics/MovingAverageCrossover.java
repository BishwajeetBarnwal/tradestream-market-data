package com.bishwajeet.tradestream.analytics;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.bishwajeet.tradestream.domain.Side;
import com.bishwajeet.tradestream.domain.Signal;
import com.bishwajeet.tradestream.domain.Tick;

/**
 * Simple moving-average crossover. A BUY signal fires when the short average moves above the long
 * average, a SELL when it moves below. The first full window only sets the baseline, so no
 * signal fires on start-up.
 */
public class MovingAverageCrossover {

    private static final MathContext MC = MathContext.DECIMAL64;

    private final int shortWindow;
    private final int longWindow;
    private final Map<String, State> states = new ConcurrentHashMap<>();

    public MovingAverageCrossover(int shortWindow, int longWindow) {
        if (shortWindow <= 0 || longWindow <= shortWindow) {
            throw new IllegalArgumentException("need 0 < shortWindow < longWindow");
        }
        this.shortWindow = shortWindow;
        this.longWindow = longWindow;
    }

    public Optional<Signal> onTick(Tick tick) {
        State state = states.computeIfAbsent(tick.symbol(), s -> new State());
        synchronized (state) {
            state.prices.addLast(tick.price());
            if (state.prices.size() > longWindow) {
                state.prices.removeFirst();
            }
            if (state.prices.size() < longWindow) {
                return Optional.empty();
            }

            BigDecimal shortAvg = average(state.prices, shortWindow);
            BigDecimal longAvg = average(state.prices, longWindow);
            int relation = shortAvg.compareTo(longAvg);
            Integer previous = state.lastRelation;
            if (relation != 0) {
                state.lastRelation = relation;
            }

            if (previous == null || relation == 0 || relation == previous) {
                return Optional.empty();
            }
            Side side = relation > 0 ? Side.BUY : Side.SELL;
            return Optional.of(new Signal(tick.symbol(), side, shortAvg, longAvg, tick.price(), tick.timestamp()));
        }
    }

    /** Average of the most recent {@code n} prices. */
    private static BigDecimal average(Deque<BigDecimal> prices, int n) {
        BigDecimal sum = BigDecimal.ZERO;
        Iterator<BigDecimal> it = prices.descendingIterator();
        for (int i = 0; i < n && it.hasNext(); i++) {
            sum = sum.add(it.next());
        }
        return sum.divide(BigDecimal.valueOf(n), MC).setScale(4, RoundingMode.HALF_EVEN);
    }

    private static final class State {
        private final Deque<BigDecimal> prices = new ArrayDeque<>();
        private Integer lastRelation;
    }
}
