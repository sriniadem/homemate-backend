package com.homemate.security.internal;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Access-token validation settings.
 *
 * @param issuer expected {@code iss} (Cognito user pool URL; local development issuer locally)
 * @param jwkSetUri Cognito JWKS URL; takes precedence over publicKey
 * @param publicKey base64 X.509 RSA public key for the local development issuer only
 * @param clientIds allowed app client ids ({@code client_id} claim)
 * @param requiredScopes scopes every token must carry (empty until Cognito scopes are defined in Step 10)
 */
@ConfigurationProperties("homemate.security.jwt")
record JwtProperties(String issuer, String jwkSetUri, String publicKey, List<String> clientIds,
		List<String> requiredScopes) {

	JwtProperties {
		clientIds = clientIds == null ? List.of() : List.copyOf(clientIds);
		requiredScopes = requiredScopes == null ? List.of() : List.copyOf(requiredScopes);
	}
}
