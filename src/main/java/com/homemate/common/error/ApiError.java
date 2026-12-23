package com.homemate.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Error body of the envelope. {@code message} must be safe to show to the user and never contain internal details.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(ErrorCode code, String message, String traceId, List<FieldErrorDetail> details,
		PlanLimitDetails planLimit) {

	public ApiError {
		details = details == null || details.isEmpty() ? null : List.copyOf(details);
	}
}
