package com.homemate.security.crypto.internal;

/**
 * HMAC-SHA-256 with the blind-index key (KMS GenerateMac on alias/homemate-blind-index in Step 10).
 */
interface MacProvider {

	byte[] mac(byte[] message);
}
