package com.bishwajeet.tradestream.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;

import com.bishwajeet.tradestream.engine.MarketDataEngine;

/** Ticks published to Kafka reach the engine; a malformed record is skipped, not fatal. */
@SpringBootTest(properties = {
        "spring.kafka.listener.auto-startup=true",
        "spring.kafka.admin.auto-create=true",
        "spring.kafka.consumer.auto-offset-reset=earliest"
})
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class KafkaIngestIntegrationTest {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private MarketDataEngine engine;

    @Test
    void ticksFromKafkaUpdateTheEngine() throws Exception {
        kafkaTemplate.send(TickTopics.TICKS, "KFK", "this is not json").get();
        kafkaTemplate.send(TickTopics.TICKS, "KFK",
                "{\"symbol\":\"KFK\",\"price\":101.25,\"volume\":500,\"timestamp\":\"2026-01-15T10:00:00Z\"}").get();

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(engine.lastPrice("KFK")).hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("101.25")));
    }
}
