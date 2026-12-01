package io.github.chaseelander.portfolio.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class StaticPriceProvider {
	private static final Map<String, BigDecimal> PRICES = Map.of(
			"AAPL", new BigDecimal("189.84"),
			"MSFT", new BigDecimal("425.22"),
			"GOOGL", new BigDecimal("176.06")
	);

	public Optional<BigDecimal> getPrice(String ticker) {
		return Optional.ofNullable(PRICES.get(ticker));
	}

	public Map<String, BigDecimal> getPrices(Collection<String> tickers) {
		return tickers.stream()
				.filter(PRICES::containsKey)
				.collect(Collectors.toUnmodifiableMap(Function.identity(), PRICES::get));
	}

}