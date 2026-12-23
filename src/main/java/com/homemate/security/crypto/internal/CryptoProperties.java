package com.homemate.security.crypto.internal;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param provider key-encryption provider: {@code local} (development and tests only) or {@code kms} (Step 10)
 * @param keyCacheTtl how long unwrapped data keys stay in memory (ADR-018: 5 minutes)
 * @param local local provider keys, base64 32 bytes each; never committed (.env / test configuration only)
 */
@ConfigurationProperties("homemate.crypto")
record CryptoProperties(String provider, Duration keyCacheTtl, Local local) {

	CryptoProperties {
		keyCacheTtl = keyCacheTtl == null ? Duration.ofMinutes(5) : keyCacheTtl;
		local = local == null ? new Local(null, null) : local;
	}

	record Local(String kek, String blindIndexKey) {
	}
}
