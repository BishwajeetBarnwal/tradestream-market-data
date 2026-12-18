package com.bishwajeet.tradestream.api;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collection;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.bishwajeet.tradestream.domain.Signal;
import com.bishwajeet.tradestream.domain.Tick;
import com.bishwajeet.tradestream.engine.MarketDataEngine;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1")
public class MarketDataController {

    private final MarketDataEngine engine;

    public MarketDataController(MarketDataEngine engine) {
        this.engine = engine;
    }

    @GetMapping("/prices")
    public Collection<Tick> prices() {
        return engine.snapshot().values();
    }

    @GetMapping("/prices/{symbol}")
    public Mono<Quote> price(@PathVariable String symbol) {
        String s = symbol.toUpperCase();
        return Mono.justOrEmpty(engine.lastTick(s))
                .map(t -> new Quote(t.symbol(), t.price(), engine.vwap(s).orElse(null), t))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "No price for " + s)));
    }

    /**
     * Live ticks as Server-Sent Events, optionally filtered: /api/v1/stream/ticks?symbols=AAPL,MSFT.
     * A heartbeat comment every 15s keeps proxies from closing idle connections.
     */
    @GetMapping(path = "/stream/ticks", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Tick>> streamTicks(@RequestParam(required = false) Set<String> symbols) {
        Flux<ServerSentEvent<Tick>> ticks = engine.ticks()
                .filter(t -> symbols == null || symbols.isEmpty() || symbols.contains(t.symbol()))
                .map(t -> ServerSentEvent.builder(t).event("tick").id(t.symbol()).build());
        return withKeepAlive(ticks);
    }

    @GetMapping(path = "/stream/signals", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Signal>> streamSignals() {
        Flux<ServerSentEvent<Signal>> signals = engine.signals()
                .map(s -> ServerSentEvent.builder(s).event("signal").build());
        return withKeepAlive(signals);
    }

    /** Sends a comment straight away (so the client sees the stream open) and every 15s after. */
    private static <T> Flux<ServerSentEvent<T>> withKeepAlive(Flux<ServerSentEvent<T>> events) {
        Flux<ServerSentEvent<T>> heartbeat = Flux.interval(Duration.ofSeconds(15))
                .map(i -> ServerSentEvent.<T>builder().comment("heartbeat").build());
        return Flux.concat(Mono.just(ServerSentEvent.<T>builder().comment("connected").build()),
                Flux.merge(events, heartbeat));
    }

    public record Quote(String symbol, BigDecimal lastPrice, BigDecimal vwap, Tick lastTick) {
    }
}
