package io.github.chaseelander.portfolio.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

interface PriceProvider {
    /**
     * Returns current prices. The result is never {@code null}; tickers without a price are absent.
     */
    Map<String, BigDecimal> currentPrices(Set<String> tickers);
}