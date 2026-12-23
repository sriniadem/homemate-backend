package com.homemate.security.internal;

import java.util.Collection;
import java.util.List;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Cognito-specific access-token checks on top of signature, expiry and issuer:
 * only access tokens (ID tokens are rejected), only known app clients, and required scopes.
 */
final class AccessTokenValidators {

	private static final OAuth2Error INVALID = new OAuth2Error("invalid_token", "The access token is not valid.",
			null);

	private AccessTokenValidators() {
	}

	static OAuth2TokenValidator<Jwt> tokenUseAccess() {
		return jwt -> "access".equals(jwt.getClaimAsString("token_use")) ? OAuth2TokenValidatorResult.success()
				: OAuth2TokenValidatorResult.failure(INVALID);
	}

	static OAuth2TokenValidator<Jwt> clientIdIn(Collection<String> allowed) {
		List<String> clients = List.copyOf(allowed);
		return jwt -> clients.contains(jwt.getClaimAsString("client_id")) ? OAuth2TokenValidatorResult.success()
				: OAuth2TokenValidatorResult.failure(INVALID);
	}

	static OAuth2TokenValidator<Jwt> hasScopes(Collection<String> required) {
		List<String> scopes = List.copyOf(required);
		return jwt -> {
			if (scopes.isEmpty()) {
				return OAuth2TokenValidatorResult.success();
			}
			String claim = jwt.getClaimAsString("scope");
			List<String> granted = claim == null ? List.of() : List.of(claim.split(" "));
			return granted.containsAll(scopes) ? OAuth2TokenValidatorResult.success()
					: OAuth2TokenValidatorResult.failure(INVALID);
		};
	}
}
