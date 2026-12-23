package com.homemate.common.web;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import com.homemate.IntegrationTest;
import com.homemate.TestKeys;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ApiErrorHandlingTest extends IntegrationTest {

	@Autowired
	MockMvc mvc;

	@Test
	void successUsesTheEnvelopeUnderApiV1() throws Exception {
		mvc.perform(authorized(post("/api/v1/test/items")).contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"Filter\",\"quantity\":2}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").value("Filter"))
			.andExpect(jsonPath("$.error").doesNotExist())
			.andExpect(jsonPath("$.timestamp").isString())
			.andExpect(header().string("X-Trace-Id", matchesPattern("[0-9a-f]{16}")));
	}

	@Test
	void controllersAreNotServedWithoutThePrefix() throws Exception {
		mvc.perform(authorized(get("/test/items")).param("size", "5"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
	}

	@Test
	void bodyValidationListsFieldErrors() throws Exception {
		mvc.perform(authorized(post("/api/v1/test/items")).contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"far too long name\",\"quantity\":0}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.data").doesNotExist())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.traceId").isString())
			.andExpect(jsonPath("$.error.details[?(@.field == 'name')].code").value("INVALID_LENGTH"))
			.andExpect(jsonPath("$.error.details[?(@.field == 'quantity')].code").value("OUT_OF_RANGE"));
	}

	@Test
	void missingRequiredFieldIsRequired() throws Exception {
		mvc.perform(authorized(post("/api/v1/test/items")).contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details[0].field").value("name"))
			.andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));
	}

	@Test
	void malformedJsonIsMalformedRequest() throws Exception {
		mvc.perform(authorized(post("/api/v1/test/items")).contentType(MediaType.APPLICATION_JSON).content("{"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
	}

	@Test
	void parameterErrorsAreValidationFailures() throws Exception {
		mvc.perform(authorized(get("/api/v1/test/items")).param("size", "500"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.details[0].code").value("OUT_OF_RANGE"));
		mvc.perform(authorized(get("/api/v1/test/items")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details[0].field").value("size"))
			.andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));
		mvc.perform(authorized(get("/api/v1/test/items/not-a-uuid")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details[0].code").value("INVALID_FORMAT"));
	}

	@Test
	void missingIfMatchIsPreconditionMissing() throws Exception {
		mvc.perform(authorized(patch("/api/v1/test/items/" + UUID.randomUUID())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PRECONDITION_MISSING"));
	}

	@Test
	void apiExceptionsKeepTheirCodeAndPlanLimit() throws Exception {
		mvc.perform(authorized(get("/api/v1/test/items/" + UUID.randomUUID())))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"))
			.andExpect(jsonPath("$.error.details").doesNotExist());
		mvc.perform(authorized(post("/api/v1/test/limited")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PLAN_LIMIT_REACHED"))
			.andExpect(jsonPath("$.error.planLimit.feature").value("PROPERTIES"))
			.andExpect(jsonPath("$.error.planLimit.limit").value(1));
	}

	@Test
	void unknownRoutesAndMethodsAreNotFound() throws Exception {
		mvc.perform(authorized(get("/api/v1/does-not-exist")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
		mvc.perform(authorized(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
			.delete("/api/v1/test/limited")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
	}

	@Test
	void unexpectedErrorsDoNotLeakDetails() throws Exception {
		mvc.perform(authorized(get("/api/v1/test/boom")))
			.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
			.andExpect(content().string(not(containsString("internal detail"))));
	}

	private static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + TestKeys.accessToken("user-1"));
	}
}
