package io.github.chaseelander.portfolio.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/** Reads prices stored in the database. Stub until Phase 4 adds the Instrument entity. */
@Component
@Primary
class DatabasePriceProvider implements PriceProvider {

  @Override
  public Map<String, BigDecimal> currentPrices(Set<String> tickers) {
    // Phase 4: resolve prices from Instrument.currentPrice in one query.
    return Map.of();
  }
}
