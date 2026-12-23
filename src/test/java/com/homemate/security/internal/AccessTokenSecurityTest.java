package com.homemate.security.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.homemate.IntegrationTest;
import com.homemate.TestKeys;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Cognito access-token rules (architecture section 7): signature, issuer, expiry, token_use=access and app client.
 */
class AccessTokenSecurityTest extends IntegrationTest {

	@Autowired
	MockMvc mvc;

	@Test
	void validAccessTokenIsAccepted() throws Exception {
		mvc.perform(get("/api/v1/test/me").header(HttpHeaders.AUTHORIZATION,
				"Bearer " + TestKeys.accessToken("cognito-sub-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.subject").value("cognito-sub-123"))
			.andExpect(jsonPath("$.data.issuer").value(TestKeys.ISSUER));
	}

	@Test
	void missingTokenIsUnauthenticatedEnvelope() throws Exception {
		mvc.perform(get("/api/v1/test/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"))
			.andExpect(jsonPath("$.error.traceId").isString());
	}

	@Test
	void idTokensAreRejected() throws Exception {
		expectUnauthenticated(TestKeys.token(claims -> claims.claim("token_use", "id")));
	}

	@Test
	void unknownAppClientIsRejected() throws Exception {
		expectUnauthenticated(TestKeys.token(claims -> claims.claim("client_id", "some-other-client")));
	}

	@Test
	void otherIssuerIsRejected() throws Exception {
		expectUnauthenticated(TestKeys.token(claims -> claims.issuer("https://evil.example")));
	}

	@Test
	void expiredTokenIsRejected() throws Exception {
		Instant past = Instant.now().minusSeconds(3600);
		expectUnauthenticated(TestKeys
			.token(claims -> claims.issueTime(Date.from(past.minusSeconds(600))).expirationTime(Date.from(past))));
	}

	@Test
	void untrustedSignatureIsRejected() throws Exception {
		expectUnauthenticated(TestKeys.tokenSignedByUnknownKey());
	}

	@Test
	void garbageTokenIsRejected() throws Exception {
		expectUnauthenticated("not-a-jwt");
	}

	@Test
	void healthProbesArePublic() throws Exception {
		mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
		mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
	}

	private void expectUnauthenticated(String token) throws Exception {
		mvc.perform(get("/api/v1/test/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
	}
}
