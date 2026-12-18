package com.bishwajeet.tradestream.ingest;

import java.util.List;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.bishwajeet.tradestream.domain.Tick;
import com.bishwajeet.tradestream.engine.MarketDataEngine;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Batch listener: pulls up to max.poll.records ticks at a time, which is far cheaper than one
 * callback per record at market-data rates. A bad record is logged and skipped so it cannot
 * block the whole partition.
 */
@Component
public class KafkaTickListener {

    private static final Logger log = LoggerFactory.getLogger(KafkaTickListener.class);

    private final MarketDataEngine engine;
    private final ObjectMapper objectMapper;

    public KafkaTickListener(MarketDataEngine engine, ObjectMapper objectMapper) {
        this.engine = engine;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = TickTopics.TICKS, groupId = "tradestream", batch = "true")
    public void onTicks(List<ConsumerRecord<String, String>> records) {
        for (ConsumerRecord<String, String> record : records) {
            try {
                engine.onTick(objectMapper.readValue(record.value(), Tick.class));
            } catch (Exception e) {
                log.warn("Skipping bad tick at {}-{}@{}: {}", record.topic(), record.partition(),
                        record.offset(), e.getMessage());
            }
        }
    }
}
