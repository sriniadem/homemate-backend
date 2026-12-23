package com.homemate;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.function.Consumer;

/**
 * Keys generated once per test JVM: nothing secret is committed, and all integration tests share one Spring
 * context. Tokens imitate Cognito access tokens.
 */
public final class TestKeys {

	public static final String ISSUER = "https://issuer.test.homemate.invalid";
	public static final String CLIENT_ID = "homemate-test-client";

	private static final KeyPair JWT_KEYS = rsa();
	private static final String KEK = random32();
	private static final String BLIND_INDEX_KEY = random32();

	private TestKeys() {
	}

	public static String jwtPublicKey() {
		return Base64.getEncoder().encodeToString(JWT_KEYS.getPublic().getEncoded());
	}

	public static String kek() {
		return KEK;
	}

	public static String blindIndexKey() {
		return BLIND_INDEX_KEY;
	}

	/** A valid access token for {@code subject}. */
	public static String accessToken(String subject) {
		return token(claims -> claims.subject(subject));
	}

	/** Valid access-token claims, then {@code customizer} to break or change them. */
	public static String token(Consumer<JWTClaimsSet.Builder> customizer) {
		return sign(JWT_KEYS, customizer);
	}

	/** Signed with a key the API does not trust. */
	public static String tokenSignedByUnknownKey() {
		return sign(rsa(), claims -> {
		});
	}

	private static String sign(KeyPair keys, Consumer<JWTClaimsSet.Builder> customizer) {
		Instant now = Instant.now();
		JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issuer(ISSUER)
			.subject("test-subject")
			.claim("token_use", "access")
			.claim("client_id", CLIENT_ID)
			.issueTime(Date.from(now))
			.expirationTime(Date.from(now.plusSeconds(600)));
		customizer.accept(claims);
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
			jwt.sign(new RSASSASigner(keys.getPrivate()));
			return jwt.serialize();
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static KeyPair rsa() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static String random32() {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		return Base64.getEncoder().encodeToString(key);
	}
}
