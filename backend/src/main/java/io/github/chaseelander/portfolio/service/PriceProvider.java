package io.github.chaseelander.portfolio.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/** Source of current market prices, looked up in one batch per valuation. */
interface PriceProvider {

  /**
   * Returns current prices for the given tickers. The result is never {@code null}; tickers
   * without a price are absent from the map.
   */
  Map<String, BigDecimal> currentPrices(Set<String> tickers);
}
