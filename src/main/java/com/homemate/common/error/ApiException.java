package com.homemate.common.error;

import java.util.List;

/**
 * Business error mapped to the response envelope with the code's HTTP status.
 * The message is shown to users: keep it plain and free of internal or personal details.
 */
public class ApiException extends RuntimeException {

	private final ErrorCode code;
	private final List<FieldErrorDetail> details;
	private final PlanLimitDetails planLimit;

	public ApiException(ErrorCode code, String message) {
		this(code, message, List.of(), null);
	}

	public ApiException(ErrorCode code, String message, List<FieldErrorDetail> details, PlanLimitDetails planLimit) {
		super(message);
		this.code = code;
		this.details = details == null ? List.of() : List.copyOf(details);
		this.planLimit = planLimit;
	}

	public static ApiException notFound() {
		return new ApiException(ErrorCode.NOT_FOUND, "The requested resource was not found.");
	}

	public ErrorCode code() {
		return code;
	}

	public List<FieldErrorDetail> details() {
		return details;
	}

	public PlanLimitDetails planLimit() {
		return planLimit;
	}
}
