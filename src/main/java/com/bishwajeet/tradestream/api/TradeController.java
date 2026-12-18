package com.bishwajeet.tradestream.api;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.bishwajeet.tradestream.domain.Side;
import com.bishwajeet.tradestream.engine.MarketDataEngine;
import com.bishwajeet.tradestream.engine.PositionBook;
import com.bishwajeet.tradestream.engine.PositionBook.BookedTrade;
import com.bishwajeet.tradestream.engine.PositionBook.PortfolioSummary;

@RestController
@RequestMapping("/api/v1")
public class TradeController {

    private final PositionBook positionBook;
    private final MarketDataEngine marketData;

    public TradeController(PositionBook positionBook, MarketDataEngine marketData) {
        this.positionBook = positionBook;
        this.marketData = marketData;
    }

    /** Books a trade. Without a price it fills at the last market price. */
    @PostMapping("/trades")
    @ResponseStatus(HttpStatus.CREATED)
    public BookedTrade book(@Valid @RequestBody TradeRequest request) {
        String symbol = request.symbol().toUpperCase();
        BigDecimal price = request.price() != null ? request.price()
                : marketData.lastPrice(symbol).orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY, "No market price for " + symbol + "; send a limit price"));
        return positionBook.book(symbol, request.side(), request.quantity(), price);
    }

    @GetMapping("/positions")
    public PortfolioSummary positions() {
        return positionBook.summary();
    }

    public record TradeRequest(
            @NotNull @Pattern(regexp = "[A-Za-z.]{1,10}") String symbol,
            @NotNull Side side,
            @Min(1) long quantity,
            @DecimalMin(value = "0.0001") BigDecimal price) {
    }
}
