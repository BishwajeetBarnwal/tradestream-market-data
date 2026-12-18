package com.bishwajeet.tradestream.domain;

public enum Side {
    BUY,
    SELL;

    public int sign() {
        return this == BUY ? 1 : -1;
    }
}
