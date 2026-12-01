package io.github.chaseelander.portfolio.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the application's {@link Clock}. Code asks for a Clock instead of calling {@code
 * Instant.now()} directly, so tests can substitute {@code Clock.fixed(...)}.
 */
@Configuration(proxyBeanMethods = false)
class ClockConfig {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
