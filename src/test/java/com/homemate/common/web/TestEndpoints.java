package com.homemate.common.web;

import com.homemate.common.error.ApiException;
import com.homemate.common.error.ErrorCode;
import com.homemate.common.error.PlanLimitDetails;
import com.homemate.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only endpoints exercising security, the /api/v1 prefix and error mapping before business endpoints exist.
 */
@RestController
class TestEndpoints {

	private final Clock clock;

	TestEndpoints(Clock clock) {
		this.clock = clock;
	}

	@GetMapping("/test/me")
	ApiResponse<Map<String, String>> me(@AuthenticationPrincipal Jwt jwt) {
		CurrentUser user = CurrentUser.from(jwt);
		return ApiResponse.ok(Map.of("subject", user.subject(), "issuer", user.issuer()), clock.instant());
	}

	@PostMapping("/test/items")
	ApiResponse<String> create(@Valid @RequestBody ItemRequest request) {
		return ApiResponse.ok(request.name(), clock.instant());
	}

	@GetMapping("/test/items/{id}")
	ApiResponse<UUID> get(@PathVariable UUID id) {
		throw ApiException.notFound();
	}

	@GetMapping("/test/items")
	ApiResponse<Integer> list(@RequestParam @Min(1) @Max(100) int size) {
		return ApiResponse.ok(size, clock.instant());
	}

	@PatchMapping("/test/items/{id}")
	ApiResponse<String> patch(@PathVariable UUID id, @RequestHeader("If-Match") String ifMatch) {
		return ApiResponse.ok(ifMatch, clock.instant());
	}

	@PostMapping("/test/limited")
	ApiResponse<Void> limited() {
		throw new ApiException(ErrorCode.PLAN_LIMIT_REACHED, "Upgrade to add more properties.", List.of(),
				new PlanLimitDetails("PROPERTIES", "FREE", 1, 1));
	}

	@GetMapping("/test/boom")
	ApiResponse<Void> boom() {
		throw new IllegalStateException("internal detail that must not leak");
	}

	record ItemRequest(@NotBlank @Size(max = 10) String name, @Min(1) Integer quantity) {
	}
}
