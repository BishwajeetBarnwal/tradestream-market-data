package com.bishwajeet.tradestream.ingest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.bishwajeet.tradestream.config.TradeStreamProperties;
import com.bishwajeet.tradestream.domain.Tick;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Publishes random-walk ticks (roughly ±0.2% per step) to Kafka for local demos. */
@Component
@ConditionalOnProperty(prefix = "tradestream.simulator", name = "enabled", havingValue = "true")
public class TickSimulator {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, BigDecimal> prices;

    public TickSimulator(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper,
                         TradeStreamProperties props) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.prices = new ConcurrentHashMap<>(props.simulator().startPrices());
    }

    @Scheduled(fixedRateString = "${tradestream.simulator.interval-ms:200}")
    public void publish() throws JsonProcessingException {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (Map.Entry<String, BigDecimal> entry : prices.entrySet()) {
            double move = 1 + random.nextGaussian() * 0.002;
            BigDecimal next = entry.getValue().multiply(BigDecimal.valueOf(move)).setScale(2, RoundingMode.HALF_EVEN);
            if (next.signum() <= 0) {
                continue;
            }
            entry.setValue(next);
            Tick tick = new Tick(entry.getKey(), next, random.nextLong(100, 5_000), Instant.now());
            kafkaTemplate.send(TickTopics.TICKS, tick.symbol(), objectMapper.writeValueAsString(tick));
        }
    }
}
