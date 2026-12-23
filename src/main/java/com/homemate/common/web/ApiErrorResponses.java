package com.homemate.common.web;

import com.homemate.common.error.ApiError;
import com.homemate.common.error.ErrorCode;
import com.homemate.common.error.FieldErrorDetail;
import com.homemate.common.error.PlanLimitDetails;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds error envelopes, both for MVC handlers and for servlet filters (authentication failures) that write
 * the response directly.
 */
@Component
public class ApiErrorResponses {

	private final JsonMapper jsonMapper;
	private final Clock clock;

	public ApiErrorResponses(JsonMapper jsonMapper, Clock clock) {
		this.jsonMapper = jsonMapper;
		this.clock = clock;
	}

	public ResponseEntity<ApiResponse<Void>> entity(ErrorCode code, String message) {
		return entity(code, message, List.of(), null);
	}

	public ResponseEntity<ApiResponse<Void>> entity(ErrorCode code, String message, List<FieldErrorDetail> details,
			PlanLimitDetails planLimit) {
		return ResponseEntity.status(code.status())
			.contentType(MediaType.APPLICATION_JSON)
			.body(body(code, message, details, planLimit));
	}

	public void write(HttpServletResponse response, ErrorCode code, String message) throws IOException {
		response.setStatus(code.status().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		jsonMapper.writeValue(response.getOutputStream(), body(code, message, List.of(), null));
	}

	private ApiResponse<Void> body(ErrorCode code, String message, List<FieldErrorDetail> details,
			PlanLimitDetails planLimit) {
		ApiError error = new ApiError(code, message, TraceIdFilter.currentTraceId(), details, planLimit);
		return ApiResponse.failure(error, clock.instant());
	}
}
