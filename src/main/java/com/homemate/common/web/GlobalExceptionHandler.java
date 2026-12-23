package com.homemate.common.web;

import com.homemate.common.error.ApiException;
import com.homemate.common.error.ErrorCode;
import com.homemate.common.error.FieldErrorDetail;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Maps exceptions to the response envelope and the approved status set
 * (200/201/202/204/400/401/403/404/409/413/429/500). Unexpected errors return INTERNAL_ERROR without details;
 * the stack trace is logged with the trace id only.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private static final Set<String> PRECONDITION_HEADERS = Set.of("if-match", "idempotency-key");

	private final ApiErrorResponses responses;

	public GlobalExceptionHandler(ApiErrorResponses responses) {
		this.responses = responses;
	}

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ApiResponse<Void>> handleApi(ApiException ex) {
		return responses.entity(ex.code(), ex.getMessage(), ex.details(), ex.planLimit());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiResponse<Void>> handleInvalidBody(MethodArgumentNotValidException ex) {
		List<FieldErrorDetail> details = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(GlobalExceptionHandler::toDetail)
			.toList();
		return responses.entity(ErrorCode.VALIDATION_FAILED, "One or more fields are invalid.", details, null);
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ApiResponse<Void>> handleInvalidParameters(HandlerMethodValidationException ex) {
		List<FieldErrorDetail> details = ex.getParameterValidationResults()
			.stream()
			.flatMap(result -> result.getResolvableErrors()
				.stream()
				.map(error -> new FieldErrorDetail(result.getMethodParameter().getParameterName(),
						codeFor(error.getCodes()), "Invalid value.")))
			.toList();
		return responses.entity(ErrorCode.VALIDATION_FAILED, "One or more fields are invalid.", details, null);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return responses.entity(ErrorCode.VALIDATION_FAILED, "One or more fields are invalid.",
				List.of(new FieldErrorDetail(ex.getName(), "INVALID_FORMAT", "Invalid value.")), null);
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException ex) {
		return responses.entity(ErrorCode.VALIDATION_FAILED, "One or more fields are invalid.",
				List.of(new FieldErrorDetail(ex.getParameterName(), "REQUIRED", "This value is required.")), null);
	}

	@ExceptionHandler(MissingRequestHeaderException.class)
	ResponseEntity<ApiResponse<Void>> handleMissingHeader(MissingRequestHeaderException ex) {
		if (PRECONDITION_HEADERS.contains(ex.getHeaderName().toLowerCase())) {
			return responses.entity(ErrorCode.PRECONDITION_MISSING,
					"The " + ex.getHeaderName() + " header is required.");
		}
		return responses.entity(ErrorCode.MALFORMED_REQUEST, "A required header is missing.");
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class })
	ResponseEntity<ApiResponse<Void>> handleUnreadable(Exception ex) {
		return responses.entity(ErrorCode.MALFORMED_REQUEST, "The request body could not be read.");
	}

	@ExceptionHandler({ NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class })
	ResponseEntity<ApiResponse<Void>> handleNoRoute(Exception ex) {
		return responses.entity(ErrorCode.NOT_FOUND, "The requested resource was not found.");
	}

	@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
	ResponseEntity<ApiResponse<Void>> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
		return responses.entity(ErrorCode.VERSION_CONFLICT,
				"This record was changed by another request. Reload it and try again.");
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
		log.error("Unhandled exception", ex);
		return responses.entity(ErrorCode.INTERNAL_ERROR, "Something went wrong. Please try again.");
	}

	private static FieldErrorDetail toDetail(FieldError error) {
		return new FieldErrorDetail(error.getField(), codeFor(error.getCodes()),
				error.getDefaultMessage() != null ? error.getDefaultMessage() : "Invalid value.");
	}

	/** Maps Bean Validation constraint names to the contract's field error codes. */
	static String codeFor(String[] constraintCodes) {
		if (constraintCodes == null) {
			return "INVALID";
		}
		for (String code : constraintCodes) {
			switch (code) {
				case "NotNull", "NotBlank", "NotEmpty" -> {
					return "REQUIRED";
				}
				case "Size", "Length" -> {
					return "INVALID_LENGTH";
				}
				case "Min", "Max", "DecimalMin", "DecimalMax", "Positive", "PositiveOrZero", "Negative",
						"NegativeOrZero", "Range" -> {
					return "OUT_OF_RANGE";
				}
				case "Pattern", "Email", "Digits", "Past", "PastOrPresent", "Future", "FutureOrPresent" -> {
					return "INVALID_FORMAT";
				}
				default -> {
				}
			}
		}
		return "INVALID";
	}
}
