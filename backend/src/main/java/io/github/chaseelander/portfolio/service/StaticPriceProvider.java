package io.github.chaseelander.portfolio.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Fixed in-memory prices, useful for demos and tests without a database. */
@Component
@ConditionalOnProperty(name = "pricing.source", havingValue = "static")
class StaticPriceProvider implements PriceProvider {

  private static final Map<String, BigDecimal> PRICES =
      Map.of(
          "AAPL", new BigDecimal("189.84"),
          "MSFT", new BigDecimal("425.22"),
          "GOOGL", new BigDecimal("176.06"));

  @Override
  public Map<String, BigDecimal> currentPrices(Set<String> tickers) {
    return tickers.stream()
        .filter(PRICES::containsKey)
        .collect(Collectors.toUnmodifiableMap(Function.identity(), PRICES::get));
  }
}
