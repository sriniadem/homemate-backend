package com.homemate.security.crypto.internal;

import com.homemate.security.crypto.KeyScope;
import java.util.UUID;

/**
 * Wraps and unwraps data keys with the key-encryption key (KEK). The AWS KMS adapter (Step 10) calls
 * GenerateDataKey/Decrypt on alias/homemate-field-encryption with the scope as KMS encryption context.
 */
interface KeyEncryptionProvider {

	/** Identifier of the KEK used for new keys; stored in data_keys.kek_id. */
	String kekId();

	/** A fresh 256-bit data key, in plaintext and wrapped under the KEK, bound to the scope. */
	GeneratedKey generate(KeyScope scope, UUID scopeId);

	/** Unwraps a stored data key; fails if it was wrapped for another scope or KEK. */
	byte[] unwrap(String kekId, byte[] wrappedKey, KeyScope scope, UUID scopeId);

	record GeneratedKey(byte[] plaintext, byte[] wrapped) {
	}
}
