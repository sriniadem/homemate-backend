package com.homemate;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base class for integration tests: full application context, Flyway-migrated PostgreSQL in Testcontainers, the
 * local crypto provider and a test JWT issuer. All subclasses share one cached context and container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		// Placeholders of application.yml; the datasource itself comes from @ServiceConnection.
		registry.add("DB_URL", () -> "jdbc:postgresql://overridden-by-service-connection/homemate");
		registry.add("DB_USERNAME", () -> "unused");
		registry.add("DB_PASSWORD", () -> "unused");
		registry.add("spring.flyway.enabled", () -> "true");
		registry.add("homemate.security.jwt.issuer", () -> TestKeys.ISSUER);
		registry.add("homemate.security.jwt.public-key", TestKeys::jwtPublicKey);
		registry.add("homemate.security.jwt.client-ids", () -> TestKeys.CLIENT_ID);
		registry.add("homemate.crypto.provider", () -> "local");
		registry.add("homemate.crypto.local.kek", TestKeys::kek);
		registry.add("homemate.crypto.local.blind-index-key", TestKeys::blindIndexKey);
	}
}
