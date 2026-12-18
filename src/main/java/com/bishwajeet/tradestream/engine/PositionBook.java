package com.bishwajeet.tradestream.engine;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.bishwajeet.tradestream.domain.Position;
import com.bishwajeet.tradestream.domain.Side;

/** Positions per symbol, marked to market with the latest tick. */
@Service
public class PositionBook {

    private final Map<String, Position> positions = new ConcurrentHashMap<>();
    private final MarketDataEngine marketData;

    public PositionBook(MarketDataEngine marketData) {
        this.marketData = marketData;
    }

    public BookedTrade book(String symbol, Side side, long quantity, BigDecimal price) {
        Position position = positions.computeIfAbsent(symbol, Position::new);
        synchronized (position) {
            position.apply(side, quantity, price);
        }
        return new BookedTrade(UUID.randomUUID(), symbol, side, quantity, price, Instant.now());
    }

    public List<PositionView> all() {
        return positions.values().stream()
                .map(this::view)
                .sorted(Comparator.comparing(PositionView::symbol))
                .toList();
    }

    public PortfolioSummary summary() {
        List<PositionView> views = all();
        BigDecimal realized = views.stream().map(PositionView::realizedPnl).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unrealized = views.stream().map(PositionView::unrealizedPnl).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PortfolioSummary(views, realized, unrealized, realized.add(unrealized));
    }

    private PositionView view(Position p) {
        synchronized (p) {
            BigDecimal mark = marketData.lastPrice(p.getSymbol()).orElse(null);
            return new PositionView(p.getSymbol(), p.getQuantity(), p.getAverageCost(), mark,
                    p.getRealizedPnl(), p.unrealizedPnl(mark));
        }
    }

    public record BookedTrade(UUID id, String symbol, Side side, long quantity, BigDecimal price, Instant bookedAt) {
    }

    public record PositionView(String symbol, long quantity, BigDecimal averageCost, BigDecimal markPrice,
                               BigDecimal realizedPnl, BigDecimal unrealizedPnl) {
    }

    public record PortfolioSummary(List<PositionView> positions, BigDecimal realizedPnl,
                                   BigDecimal unrealizedPnl, BigDecimal totalPnl) {
    }
}
