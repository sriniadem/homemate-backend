package com.homemate.security.crypto.internal;

import com.homemate.security.crypto.KeyScope;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Local stand-ins for AWS KMS, for development and tests only. Keys come from configuration (.env), are never
 * committed, and CryptoConfiguration refuses this provider in staging and production profiles.
 */
final class LocalKeyProviders {

	static final String LOCAL_KEK_ID = "local:v1";

	private static final int NONCE_BYTES = 12;
	private static final int TAG_BITS = 128;

	private LocalKeyProviders() {
	}

	static byte[] decodeKey(String base64, String name) {
		if (base64 == null || base64.isBlank()) {
			throw new IllegalStateException(name + " must be set for the local crypto provider");
		}
		byte[] key = Base64.getDecoder().decode(base64.trim());
		if (key.length != 32) {
			throw new IllegalStateException(name + " must be 32 bytes (base64)");
		}
		return key;
	}

	/** AES-256-GCM key wrapping; the scope is bound as AAD like the KMS encryption context. */
	static final class LocalKeyEncryptionProvider implements KeyEncryptionProvider {

		private final SecretKeySpec kek;
		private final SecureRandom random = new SecureRandom();

		LocalKeyEncryptionProvider(byte[] kek) {
			this.kek = new SecretKeySpec(kek, "AES");
		}

		@Override
		public String kekId() {
			return LOCAL_KEK_ID;
		}

		@Override
		public GeneratedKey generate(KeyScope scope, UUID scopeId) {
			byte[] dataKey = new byte[32];
			random.nextBytes(dataKey);
			byte[] nonce = new byte[NONCE_BYTES];
			random.nextBytes(nonce);
			try {
				Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
				cipher.init(Cipher.ENCRYPT_MODE, kek, new GCMParameterSpec(TAG_BITS, nonce));
				cipher.updateAAD(aad(scope, scopeId));
				byte[] sealed = cipher.doFinal(dataKey);
				byte[] wrapped = new byte[NONCE_BYTES + sealed.length];
				System.arraycopy(nonce, 0, wrapped, 0, NONCE_BYTES);
				System.arraycopy(sealed, 0, wrapped, NONCE_BYTES, sealed.length);
				return new GeneratedKey(dataKey, wrapped);
			}
			catch (GeneralSecurityException ex) {
				throw new IllegalStateException("Data key generation failed", ex);
			}
		}

		@Override
		public byte[] unwrap(String kekId, byte[] wrappedKey, KeyScope scope, UUID scopeId) {
			if (!LOCAL_KEK_ID.equals(kekId)) {
				throw new IllegalStateException("Data key was wrapped by another key-encryption key");
			}
			try {
				Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
				cipher.init(Cipher.DECRYPT_MODE, kek, new GCMParameterSpec(TAG_BITS, wrappedKey, 0, NONCE_BYTES));
				cipher.updateAAD(aad(scope, scopeId));
				return cipher.doFinal(wrappedKey, NONCE_BYTES, wrappedKey.length - NONCE_BYTES);
			}
			catch (GeneralSecurityException ex) {
				throw new IllegalStateException("Data key could not be unwrapped", ex);
			}
		}

		private static byte[] aad(KeyScope scope, UUID scopeId) {
			return ("homemate-data-key|" + scope + "|" + scopeId).getBytes(StandardCharsets.UTF_8);
		}
	}

	static final class LocalMacProvider implements MacProvider {

		private final SecretKeySpec key;

		LocalMacProvider(byte[] key) {
			this.key = new SecretKeySpec(key, "HmacSHA256");
		}

		@Override
		public byte[] mac(byte[] message) {
			try {
				Mac mac = Mac.getInstance("HmacSHA256");
				mac.init(key);
				return mac.doFinal(message);
			}
			catch (GeneralSecurityException ex) {
				throw new IllegalStateException("HMAC failed", ex);
			}
		}
	}
}
