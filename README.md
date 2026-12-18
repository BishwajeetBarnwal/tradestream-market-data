# TradeStream – Reactive Market-Data Processor

![CI](https://github.com/BishwajeetBarnwal/tradestream-market-data/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring WebFlux](https://img.shields.io/badge/Spring-WebFlux-brightgreen)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-3.8-black)

Takes in a stream of price ticks from Kafka, keeps the latest prices and VWAP, runs a
moving-average crossover strategy, books trades into positions with **live mark-to-market P&L**,
and pushes everything to clients over **Server-Sent Events**.

```mermaid
flowchart LR
    SIM[TickSimulator<br/>random walk] -- market.ticks.v1<br/>key = symbol --> K[(Kafka)]
    K -- batch listener --> E[MarketDataEngine]
    E --> PB[Last price + VWAP]
    E --> ST[MA crossover strategy]
    E -- best-effort multicast --> SSE1[/SSE /stream/ticks/]
    ST -- signals --> SSE2[/SSE /stream/signals/]
    T[POST /trades] --> POS[PositionBook<br/>avg cost, realised P&L]
    PB -- mark price --> POS
    POS --> GP[GET /positions<br/>unrealised + total P&L]
```

## What it shows

- **Reactive streaming** with Spring WebFlux and Reactor sinks: many SSE clients share one feed, a slow
  client misses ticks instead of slowing ingestion, and keep-alive comments stop proxies from closing idle streams.
- **Kafka at market-data rates**: batch listener (`max.poll.records=500`), symbol as key so each instrument stays
  ordered, `lz4` compression and `linger.ms` batching on the producer, bad records skipped and logged.
- **Correct trading maths with `BigDecimal`**: average-cost positions, realised P&L on reductions, flipping
  from long to short through zero, unrealised P&L at the last price.
- **Signals**: short/long moving-average crossover per symbol, no false signal on start-up.
- **Observability**: Micrometer counters (`tradestream.ticks.processed`, `tradestream.signals.emitted`) on `/actuator/prometheus`.
- Java 21 **virtual threads** enabled for blocking work.

## Tech stack

Java 21 · Spring Boot 3.5 · Spring WebFlux · Project Reactor · Spring Kafka · Micrometer/Prometheus ·
JUnit 5 · Reactor Test (StepVerifier) · Embedded Kafka · Docker · GitHub Actions

## Run it

```bash
docker compose up --build
```

The built-in simulator publishes ticks for AAPL, MSFT, JPM, HSBA.L and VOD.L every 200 ms.

```bash
curl -N "localhost:8090/api/v1/stream/ticks?symbols=AAPL,JPM"     # live ticks (SSE)
curl -N localhost:8090/api/v1/stream/signals                        # BUY / SELL crossovers
curl localhost:8090/api/v1/prices/AAPL                              # last price + VWAP

curl -X POST localhost:8090/api/v1/trades -H 'Content-Type: application/json' \
  -d '{"symbol":"AAPL","side":"BUY","quantity":100}'                # fills at market
curl localhost:8090/api/v1/positions                                # live P&L
```

## Tests

```bash
mvn verify
```

| Test | What it proves |
|---|---|
| `PositionTest` | average cost, partial close, close to flat, flip long→short, cover short |
| `MovingAverageCrossoverTest` | BUY/SELL on crossover only, no start-up signal, symbols independent |
| `VwapCalculatorTest` | volume weighting, zero-volume ticks ignored |
| `TradeStreamApiTest` | REST + SSE end to end on a real Netty server (WebTestClient + StepVerifier) |
| `KafkaIngestIntegrationTest` | ticks via embedded Kafka reach the engine, poison message skipped |

## Design notes

- State is in memory, which is right for a single market-data node. To scale out, partition by symbol
  (Kafka already does) and keep positions in a store such as Redis or a database.
- `directBestEffort` sinks favour freshness over completeness, which suits prices. Signals or fills that
  must not be lost would go to Kafka, not only to SSE.
- The strategy is deliberately simple; the `onTick → Optional<Signal>` shape makes it easy to plug in others.
