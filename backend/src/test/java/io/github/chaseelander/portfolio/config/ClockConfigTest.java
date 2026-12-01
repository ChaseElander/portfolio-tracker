package io.github.chaseelander.portfolio.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Verifies the Clock bean is a single, shared UTC instance. */
class ClockConfigTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner().withUserConfiguration(ClockConfig.class);

  @Test
  void shouldRegisterClockAsSingletonWhenContextStarts() {
    // Checks the bean definition, not instance identity: Clock.systemUTC() returns a cached
    // JDK object, so isSameAs would pass even if the bean were prototype-scoped.
    contextRunner.run(
        context ->
            assertThat(context.getBeanFactory().getBeanDefinition("clock").isSingleton())
                .isTrue());
  }

  @Test
  void shouldReturnSameInstanceWhenClockRequestedTwice() {
    contextRunner.run(
        context -> {
          // Act
          Clock first = context.getBean(Clock.class);
          Clock second = context.getBean(Clock.class);

          // Assert
          assertThat(first).isSameAs(second);
        });
  }

  @Test
  void shouldUseUtcWhenClockCreated() {
    contextRunner.run(
        context -> assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC));
  }
}
