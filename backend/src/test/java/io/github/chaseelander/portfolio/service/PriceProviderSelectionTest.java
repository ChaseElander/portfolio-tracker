package io.github.chaseelander.portfolio.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Verifies that {@code pricing.source} decides which PriceProvider bean exists. */
class PriceProviderSelectionTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withUserConfiguration(DatabasePriceProvider.class, StaticPriceProvider.class);

  @Test
  void shouldUseDatabaseProviderWhenSourceIsDatabase() {
    contextRunner
        .withPropertyValues("pricing.source=database")
        .run(
            context ->
                assertThat(context)
                    .hasSingleBean(PriceProvider.class)
                    .getBean(PriceProvider.class)
                    .isInstanceOf(DatabasePriceProvider.class));
  }

  @Test
  void shouldUseStaticProviderWhenSourceIsStatic() {
    contextRunner
        .withPropertyValues("pricing.source=static")
        .run(
            context ->
                assertThat(context)
                    .hasSingleBean(PriceProvider.class)
                    .getBean(PriceProvider.class)
                    .isInstanceOf(StaticPriceProvider.class));
  }

  @Test
  void shouldRegisterNoProviderWhenSourceIsMissing() {
    contextRunner.run(context -> assertThat(context).doesNotHaveBean(PriceProvider.class));
  }

  @Test
  void shouldRegisterNoProviderWhenSourceIsUnknown() {
    contextRunner
        .withPropertyValues("pricing.source=databse")
        .run(context -> assertThat(context).doesNotHaveBean(PriceProvider.class));
  }
}
