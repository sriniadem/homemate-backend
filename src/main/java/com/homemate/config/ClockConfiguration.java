package com.homemate.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * System timestamps are UTC (database standards). Inject {@link Clock} instead of calling now() directly so
 * time-dependent rules (overdue, expiring soon, quotas) can be tested.
 */
@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}
}
