package com.bishwajeet.tradestream.config;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "tradestream")
public record TradeStreamProperties(
        @DefaultValue Strategy strategy,
        @DefaultValue Simulator simulator) {

    public record Strategy(
            @DefaultValue("5") int shortWindow,
            @DefaultValue("20") int longWindow) {
    }

    /**
     * Random-walk price feed that publishes to Kafka, so the platform can be run without a real
     * market-data vendor.
     */
    public record Simulator(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("200") long intervalMs,
            Map<String, BigDecimal> startPrices) {
    }
}
