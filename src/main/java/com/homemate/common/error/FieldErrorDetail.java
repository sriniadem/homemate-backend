package com.homemate.common.error;

/**
 * One invalid field: JSON property path, machine-readable code (e.g. REQUIRED, OUT_OF_RANGE) and a safe message.
 */
public record FieldErrorDetail(String field, String code, String message) {
}
