package com.homemate.security;

import java.util.Optional;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The authenticated caller as identified by the validated access token. {@code issuer} + {@code subject} identify
 * the Cognito identity; the HomeMate user record is resolved from them by the user module.
 * The email claim is the verified email added by the Cognito pre-token-generation trigger.
 */
public record CurrentUser(String issuer, String subject, Optional<String> email) {

	public static CurrentUser from(Jwt jwt) {
		return new CurrentUser(jwt.getIssuer() != null ? jwt.getIssuer().toString() : null, jwt.getSubject(),
				Optional.ofNullable(jwt.getClaimAsString("email")));
	}
}
