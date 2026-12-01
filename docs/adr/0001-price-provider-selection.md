# ADR 0001: Select the price provider by configuration property

- **Status:** Accepted
- **Date:** 2026-12-01

## Context

`PortfolioValuationService` depends on the `PriceProvider` interface (DESIGN.md §4). v1 has two
implementations: `DatabasePriceProvider` (prices stored on `instrument.current_price`) and
`StaticPriceProvider` (fixed in-memory prices for demos and local development). Project 3 adds a
live market-data implementation. With more than one implementation registered, Spring cannot
inject a single `PriceProvider` and fails at startup with `NoUniqueBeanDefinitionException`.

The interface is batched (`Map<String, BigDecimal> currentPrices(Set<String> tickers)`) so a
valuation makes one price lookup rather than one per holding (NFR-8).

## Decision

Each implementation is annotated with `@ConditionalOnProperty(name = "pricing.source",
havingValue = ...)`, so exactly one provider bean is registered. `application.yml` sets
`pricing.source: database`; the `dev` profile sets `static`. There is no `matchIfMissing`
fallback: a missing or misspelled value registers no provider and the application fails at
startup.

## Alternatives considered

- **`@Primary` on one implementation.** Simple, but the choice is compiled into the class.
  Switching sources means editing and redeploying code.
- **`@Qualifier("beanName")` at each injection point.** Every consumer must name the bean, the
  name is an unchecked string that goes stale if a class is renamed, and switching sources
  means editing every consumer.
- **`@Profile` on each implementation.** Ties the price source to the environment name; a
  property keeps the two independent (for example, `static` prices in an integration test
  under any profile).

## Consequences

- Switching to a live feed in project 3 is a configuration change, not a code change.
- Only the selected provider is instantiated; the other bean never exists.
- Misconfiguration fails fast at startup with a clear "could not be found" error instead of
  silently serving the wrong prices.
- The selection is covered by fast `ApplicationContextRunner` tests
  (`PriceProviderSelectionTest`), and the `--debug` conditions report shows which provider
  matched and why.
- Every new provider must declare its own `havingValue`, and the valid values should be
  documented next to `pricing.source` in `application.yml`.
