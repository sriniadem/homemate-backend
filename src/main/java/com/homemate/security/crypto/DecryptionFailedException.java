package com.homemate.security.crypto;

/**
 * A value could not be decrypted: wrong context, tampered or malformed ciphertext, or a destroyed key.
 * Results in 500 INTERNAL_ERROR and an alert; never return ciphertext instead.
 * The message never contains plaintext, ciphertext or key material.
 */
public class DecryptionFailedException extends RuntimeException {

	private final boolean keyDestroyed;

	public DecryptionFailedException(String message, boolean keyDestroyed, Throwable cause) {
		super(message, cause);
		this.keyDestroyed = keyDestroyed;
	}

	/** True when the data key was crypto-shredded (the owner's account or property was deleted). */
	public boolean keyDestroyed() {
		return keyDestroyed;
	}
}
