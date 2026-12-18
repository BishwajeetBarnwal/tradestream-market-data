package com.bishwajeet.tradestream.engine;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.bishwajeet.tradestream.analytics.MovingAverageCrossover;
import com.bishwajeet.tradestream.analytics.VwapCalculator;
import com.bishwajeet.tradestream.config.TradeStreamProperties;
import com.bishwajeet.tradestream.domain.Signal;
import com.bishwajeet.tradestream.domain.Tick;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

/**
 * Central hot path: every tick updates the last price, VWAP and the strategy, and is pushed to
 * live subscribers. Subscribers are fed through best-effort multicast sinks, so a slow SSE client
 * misses ticks instead of slowing down ingestion. Emission is serialised because sinks require it.
 */
@Service
public class MarketDataEngine {

    private final Map<String, Tick> lastTicks = new ConcurrentHashMap<>();
    private final MovingAverageCrossover strategy;
    private final VwapCalculator vwap = new VwapCalculator();

    // directBestEffort: no replay of stale ticks, and a subscriber that cannot keep up simply misses ticks
    private final Sinks.Many<Tick> tickSink = Sinks.many().multicast().directBestEffort();
    private final Sinks.Many<Signal> signalSink = Sinks.many().multicast().directBestEffort();

    private final Counter ticksCounter;
    private final Counter signalsCounter;

    public MarketDataEngine(TradeStreamProperties props, MeterRegistry meterRegistry) {
        this.strategy = new MovingAverageCrossover(props.strategy().shortWindow(), props.strategy().longWindow());
        this.ticksCounter = meterRegistry.counter("tradestream.ticks.processed");
        this.signalsCounter = meterRegistry.counter("tradestream.signals.emitted");
    }

    public void onTick(Tick tick) {
        lastTicks.merge(tick.symbol(), tick,
                (old, latest) -> latest.timestamp().isBefore(old.timestamp()) ? old : latest);
        vwap.onTick(tick);
        ticksCounter.increment();
        synchronized (tickSink) {
            tickSink.tryEmitNext(tick);
        }

        strategy.onTick(tick).ifPresent(signal -> {
            signalsCounter.increment();
            synchronized (signalSink) {
                signalSink.tryEmitNext(signal);
            }
        });
    }

    public Optional<Tick> lastTick(String symbol) {
        return Optional.ofNullable(lastTicks.get(symbol));
    }

    public Optional<BigDecimal> lastPrice(String symbol) {
        return lastTick(symbol).map(Tick::price);
    }

    public Map<String, Tick> snapshot() {
        return Map.copyOf(lastTicks);
    }

    public Optional<BigDecimal> vwap(String symbol) {
        return vwap.vwap(symbol);
    }

    public Flux<Tick> ticks() {
        return tickSink.asFlux();
    }

    public Flux<Signal> signals() {
        return signalSink.asFlux();
    }
}
