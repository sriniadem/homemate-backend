package com.homemate.security.crypto;

import java.util.UUID;

/**
 * Data key lifecycle (ADR-018).
 */
public interface DataKeyManagement {

	/**
	 * Retires the active key of the scope and creates a new active key. Existing values stay readable with the
	 * retired key; new values use the new key. Re-encryption of old values is a separate background job.
	 */
	void rotate(KeyScope scope, UUID scopeId);

	/**
	 * Crypto-shredding: destroys every key of the scope (wrapped key removed). All values encrypted under the scope
	 * become permanently unreadable once the transaction commits.
	 */
	void destroy(KeyScope scope, UUID scopeId);
}
