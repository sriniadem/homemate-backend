package com.homemate.security.crypto;

/**
 * Encrypts and decrypts sensitive column values with the per-user or per-property data key (AES-256-GCM).
 * Output format: {@code 0x01 | data key id (16 bytes) | nonce (12 bytes) | ciphertext and tag}.
 * <p>
 * Decrypt only to return a value to its owner or when the system must use it; never log, cache or publish
 * plaintext. Must be called inside the transaction that writes the row when a new user or property is created,
 * because the first call for a scope creates its data key.
 */
public interface FieldEncryptionService {

	/** Maximum plaintext size in bytes (the encrypted_value domain allows 1 MB including overhead). */
	int MAX_PLAINTEXT_BYTES = 1_048_576 - 45;

	byte[] encrypt(String plaintext, EncryptionContext context);

	String decrypt(byte[] ciphertext, EncryptionContext context);

	/** Null-preserving variant for optional columns. */
	default byte[] encryptNullable(String plaintext, EncryptionContext context) {
		return plaintext == null ? null : encrypt(plaintext, context);
	}

	/** Null-preserving variant for optional columns. */
	default String decryptNullable(byte[] ciphertext, EncryptionContext context) {
		return ciphertext == null ? null : decrypt(ciphertext, context);
	}
}
