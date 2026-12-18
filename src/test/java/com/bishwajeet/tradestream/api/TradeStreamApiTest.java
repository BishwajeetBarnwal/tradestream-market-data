package com.bishwajeet.tradestream.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.bishwajeet.tradestream.domain.Tick;
import com.bishwajeet.tradestream.engine.MarketDataEngine;

import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class TradeStreamApiTest {

    @Autowired
    private WebTestClient client;
    @Autowired
    private MarketDataEngine engine;

    private static Tick tick(String symbol, String price) {
        return new Tick(symbol, new BigDecimal(price), 100, Instant.now());
    }

    @Test
    void quoteReturnsLastPriceAndVwap() {
        engine.onTick(tick("QTE", "10.00"));
        engine.onTick(tick("QTE", "12.00"));

        client.get().uri("/api/v1/prices/QTE").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.lastPrice").isEqualTo(12.00)
                .jsonPath("$.vwap").isEqualTo(11.0);
    }

    @Test
    void unknownSymbolIs404() {
        client.get().uri("/api/v1/prices/NOPE").exchange().expectStatus().isNotFound();
    }

    @Test
    void tradesBuildPositionsWithLivePnl() {
        engine.onTick(tick("PNL", "50.00"));

        client.post().uri("/api/v1/trades").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"symbol\":\"PNL\",\"side\":\"BUY\",\"quantity\":10}")   // fills at market (50)
                .exchange().expectStatus().isCreated()
                .expectBody().jsonPath("$.price").isEqualTo(50.00);

        engine.onTick(tick("PNL", "55.00"));

        client.get().uri("/api/v1/positions").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.positions[0].symbol").isEqualTo("PNL")
                .jsonPath("$.positions[0].quantity").isEqualTo(10)
                .jsonPath("$.positions[0].unrealizedPnl").isEqualTo(50.0);
    }

    @Test
    void invalidTradeIsBadRequest() {
        client.post().uri("/api/v1/trades").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"symbol\":\"PNL\",\"side\":\"BUY\",\"quantity\":0}")
                .exchange().expectStatus().isBadRequest();
    }

    @Test
    void streamsOnlyTheRequestedSymbolsOverSse() {
        // keep publishing in the background while the client connects
        Flux.interval(Duration.ofMillis(100)).take(60)
                .doOnNext(i -> {
                    engine.onTick(tick("OTHER", "1.00"));
                    engine.onTick(tick("SSE1", "2." + (i % 10)));
                })
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe();

        Flux<ServerSentEvent<Tick>> stream = client.get().uri("/api/v1/stream/ticks?symbols=SSE1")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(new ParameterizedTypeReference<ServerSentEvent<Tick>>() { })
                .getResponseBody();

        StepVerifier.create(stream.filter(e -> e.data() != null).take(2))
                .assertNext(e -> assertThat(e.data().symbol()).isEqualTo("SSE1"))
                .assertNext(e -> assertThat(e.data().symbol()).isEqualTo("SSE1"))
                .thenCancel()
                .verify(Duration.ofSeconds(10));
    }
}
