package com.homemate.security.crypto.internal;

import com.homemate.security.crypto.internal.LocalKeyProviders.LocalKeyEncryptionProvider;
import com.homemate.security.crypto.internal.LocalKeyProviders.LocalMacProvider;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Selects the key providers. {@code local} is for development and tests and is refused under the prod and staging
 * profiles; {@code kms} (AWS KMS adapter) arrives with the AWS infrastructure in Step 10.
 */
@Configuration(proxyBeanMethods = false)
class CryptoConfiguration {

	private static final Set<String> PROTECTED_PROFILES = Set.of("prod", "production", "staging");

	@Bean
	KeyEncryptionProvider keyEncryptionProvider(CryptoProperties properties, Environment environment) {
		requireLocal(properties, environment);
		return new LocalKeyEncryptionProvider(
				LocalKeyProviders.decodeKey(properties.local().kek(), "homemate.crypto.local.kek"));
	}

	@Bean
	MacProvider macProvider(CryptoProperties properties, Environment environment) {
		requireLocal(properties, environment);
		return new LocalMacProvider(LocalKeyProviders.decodeKey(properties.local().blindIndexKey(),
				"homemate.crypto.local.blind-index-key"));
	}

	@Bean
	DefaultFieldEncryptionService fieldEncryptionService(DataKeyRepository repository,
			KeyEncryptionProvider keyEncryptionProvider, CryptoProperties properties) {
		return new DefaultFieldEncryptionService(repository, keyEncryptionProvider, properties.keyCacheTtl());
	}

	@Bean
	DefaultBlindIndexService blindIndexService(MacProvider macProvider) {
		return new DefaultBlindIndexService(macProvider);
	}

	private static void requireLocal(CryptoProperties properties, Environment environment) {
		String provider = properties.provider();
		if ("kms".equals(provider)) {
			throw new IllegalStateException("homemate.crypto.provider=kms is not available until Step 10");
		}
		if (!"local".equals(provider)) {
			throw new IllegalStateException("homemate.crypto.provider must be 'local' or 'kms', was: " + provider);
		}
		for (String profile : environment.getActiveProfiles()) {
			if (PROTECTED_PROFILES.contains(profile)) {
				throw new IllegalStateException("The local crypto provider must not run under profile " + profile);
			}
		}
	}
}
