package io.github.chaseelander.portfolio.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

@Component
public class DatabasePriceProvider {

	// Phase 4: resolve prices using Instrument.
	public Optional<BigDecimal> getPrice(String ticker) {
		return Optional.empty();
	}
}
