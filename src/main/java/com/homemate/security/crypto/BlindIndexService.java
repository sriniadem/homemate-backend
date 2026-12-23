package com.homemate.security.crypto;

/**
 * Keyed hash (HMAC-SHA-256) for exact-match lookups of encrypted values, e.g. finding a device by push token.
 * The purpose separates index spaces so equal values in different contexts produce different hashes.
 */
public interface BlindIndexService {

	/** 32-byte keyed hash of {@code value} for the given purpose (lower-case identifier, e.g. "push_token"). */
	byte[] index(String purpose, String value);
}
