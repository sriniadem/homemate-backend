package com.homemate.common.web;

import com.homemate.common.error.ApiError;
import java.time.Instant;

/**
 * Response envelope for every JSON response (docs/05-api/README.md section 3):
 * {@code {success, data, error, timestamp}}. Both data and error are always present; one of them is null.
 */
public record ApiResponse<T>(boolean success, T data, ApiError error, Instant timestamp) {

	public static <T> ApiResponse<T> ok(T data, Instant now) {
		return new ApiResponse<>(true, data, null, now);
	}

	public static ApiResponse<Void> failure(ApiError error, Instant now) {
		return new ApiResponse<>(false, null, error, now);
	}
}
