package com.homemate.security.internal;

import com.homemate.common.error.ErrorCode;
import com.homemate.common.web.ApiErrorResponses;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.util.StringUtils;

/**
 * Stateless bearer-token API. Every endpoint requires a valid Cognito access token except health probes.
 * Authorization failures use the response envelope: missing or invalid token → 401 UNAUTHENTICATED;
 * denied access → 404 NOT_FOUND so the existence of other users' resources is never revealed.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, ApiErrorResponses errors) throws Exception {
		AuthenticationEntryPoint unauthenticated = (request, response, ex) -> {
			response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
			errors.write(response, ErrorCode.UNAUTHENTICATED, "Sign in again to continue.");
		};
		AccessDeniedHandler denied = (request, response, ex) -> errors.write(response, ErrorCode.NOT_FOUND,
				"The requested resource was not found.");

		http.csrf(csrf -> csrf.disable())
			.cors(cors -> cors.disable())
			.httpBasic(basic -> basic.disable())
			.formLogin(form -> form.disable())
			.logout(logout -> logout.disable())
			.requestCache(cache -> cache.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info")
				.permitAll()
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer(oauth -> oauth.jwt(jwt -> {
			}).authenticationEntryPoint(unauthenticated).accessDeniedHandler(denied))
			.exceptionHandling(ex -> ex.authenticationEntryPoint(unauthenticated).accessDeniedHandler(denied));
		return http.build();
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties properties) {
		if (!StringUtils.hasText(properties.issuer())) {
			throw new IllegalStateException("homemate.security.jwt.issuer must be set");
		}
		if (properties.clientIds().isEmpty()) {
			throw new IllegalStateException("homemate.security.jwt.client-ids must list at least one app client");
		}
		NimbusJwtDecoder decoder;
		if (StringUtils.hasText(properties.jwkSetUri())) {
			decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
		}
		else if (StringUtils.hasText(properties.publicKey())) {
			decoder = NimbusJwtDecoder.withPublicKey(parseRsaPublicKey(properties.publicKey())).build();
		}
		else {
			throw new IllegalStateException(
					"Set homemate.security.jwt.jwk-set-uri (Cognito) or public-key (local development issuer)");
		}
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				JwtValidators.createDefaultWithIssuer(properties.issuer()), AccessTokenValidators.tokenUseAccess(),
				AccessTokenValidators.clientIdIn(properties.clientIds()),
				AccessTokenValidators.hasScopes(properties.requiredScopes())));
		return decoder;
	}

	private static RSAPublicKey parseRsaPublicKey(String base64) {
		try {
			byte[] der = Base64.getDecoder().decode(base64.trim());
			return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
		}
		catch (Exception ex) {
			throw new IllegalStateException("homemate.security.jwt.public-key is not a base64 X.509 RSA public key",
					ex);
		}
	}
}
