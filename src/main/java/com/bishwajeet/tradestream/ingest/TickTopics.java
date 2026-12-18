package com.bishwajeet.tradestream.ingest;

public final class TickTopics {

    /** Keyed by symbol, so ticks for one instrument stay in order on one partition. */
    public static final String TICKS = "market.ticks.v1";

    private TickTopics() {
    }
}
