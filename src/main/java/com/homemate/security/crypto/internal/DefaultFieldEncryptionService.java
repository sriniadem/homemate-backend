package com.homemate.security.crypto.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.homemate.security.crypto.DataKeyManagement;
import com.homemate.security.crypto.DecryptionFailedException;
import com.homemate.security.crypto.EncryptionContext;
import com.homemate.security.crypto.FieldEncryptionService;
import com.homemate.security.crypto.KeyScope;
import com.homemate.security.crypto.internal.DataKeyRepository.StoredKey;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * AES-256-GCM field encryption with envelope-encrypted data keys (ADR-018).
 * <p>
 * Unwrapped data keys are cached in memory for the configured TTL. A key created or rotated in a transaction is
 * cached only after that transaction commits; until then it is visible only to its own transaction, so a rollback
 * can never leave cached ciphertext that refers to a key that does not exist. Plaintext is never logged or cached.
 */
class DefaultFieldEncryptionService implements FieldEncryptionService, DataKeyManagement {

	private static final Logger log = LoggerFactory.getLogger(DefaultFieldEncryptionService.class);

	static final byte FORMAT_VERSION = 0x01;
	private static final int KEY_ID_BYTES = 16;
	private static final int HEADER_BYTES = 1 + KEY_ID_BYTES;
	private static final int NONCE_BYTES = 12;
	private static final int TAG_BITS = 128;
	private static final int MIN_CIPHERTEXT_BYTES = HEADER_BYTES + NONCE_BYTES + TAG_BITS / 8;

	private final DataKeyRepository repository;
	private final KeyEncryptionProvider keyProvider;
	private final SecureRandom random = new SecureRandom();
	private final Cache<UUID, DataKey> keysById;
	private final Cache<ScopeRef, DataKey> activeKeys;

	DefaultFieldEncryptionService(DataKeyRepository repository, KeyEncryptionProvider keyProvider, Duration ttl) {
		this.repository = repository;
		this.keyProvider = keyProvider;
		this.keysById = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(50_000).build();
		this.activeKeys = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(50_000).build();
	}

	@Override
	@Transactional
	public byte[] encrypt(String plaintext, EncryptionContext context) {
		if (plaintext == null) {
			throw new IllegalArgumentException("plaintext must not be null; use encryptNullable");
		}
		byte[] data = plaintext.getBytes(StandardCharsets.UTF_8);
		if (data.length > MAX_PLAINTEXT_BYTES) {
			throw new IllegalArgumentException("plaintext exceeds " + MAX_PLAINTEXT_BYTES + " bytes");
		}
		DataKey key = activeKey(new ScopeRef(context.scope(), context.scopeId()));
		byte[] header = header(key.id());
		byte[] nonce = new byte[NONCE_BYTES];
		random.nextBytes(nonce);
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, key.secret(), new GCMParameterSpec(TAG_BITS, nonce));
			cipher.updateAAD(aad(header, context));
			byte[] sealed = cipher.doFinal(data);
			return ByteBuffer.allocate(HEADER_BYTES + NONCE_BYTES + sealed.length)
				.put(header)
				.put(nonce)
				.put(sealed)
				.array();
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Encryption failed", ex);
		}
	}

	@Override
	@Transactional(readOnly = true)
	public String decrypt(byte[] ciphertext, EncryptionContext context) {
		if (ciphertext == null || ciphertext.length < MIN_CIPHERTEXT_BYTES || ciphertext[0] != FORMAT_VERSION) {
			throw failure("Malformed ciphertext", context, false, null);
		}
		ByteBuffer buffer = ByteBuffer.wrap(ciphertext, 1, KEY_ID_BYTES);
		UUID keyId = new UUID(buffer.getLong(), buffer.getLong());
		DataKey key = keyById(keyId, context);
		if (key.scope() != context.scope() || !key.scopeId().equals(context.scopeId())) {
			throw failure("Data key belongs to another scope", context, false, null);
		}
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, key.secret(),
					new GCMParameterSpec(TAG_BITS, ciphertext, HEADER_BYTES, NONCE_BYTES));
			cipher.updateAAD(aad(Arrays.copyOf(ciphertext, HEADER_BYTES), context));
			int offset = HEADER_BYTES + NONCE_BYTES;
			return new String(cipher.doFinal(ciphertext, offset, ciphertext.length - offset), StandardCharsets.UTF_8);
		}
		catch (AEADBadTagException ex) {
			throw failure("Authentication tag mismatch", context, false, ex);
		}
		catch (GeneralSecurityException ex) {
			throw failure("Decryption failed", context, false, ex);
		}
	}

	@Override
	@Transactional
	public void rotate(KeyScope scope, UUID scopeId) {
		ScopeRef ref = new ScopeRef(scope, scopeId);
		repository.lockScope(scope, scopeId);
		KeyEncryptionProvider.GeneratedKey generated = keyProvider.generate(scope, scopeId);
		UUID newId = UUID.randomUUID();
		Optional<UUID> retired = repository.rotate(newId, scope, scopeId, keyProvider.kekId(), generated.wrapped());
		DataKey key = new DataKey(newId, scope, scopeId, new SecretKeySpec(generated.plaintext(), "AES"));
		Arrays.fill(generated.plaintext(), (byte) 0);
		activeKeys.invalidate(ref);
		pending().active.put(ref, key);
		pending().byId.put(newId, key);
		afterCommit(() -> {
			activeKeys.invalidate(ref);
			keysById.put(newId, key);
		});
		log.atInfo()
			.addKeyValue("scope", scope)
			.addKeyValue("scopeId", scopeId)
			.addKeyValue("keyId", newId)
			.addKeyValue("retiredKeyId", retired.orElse(null))
			.log("Data key rotated");
	}

	@Override
	@Transactional
	public void destroy(KeyScope scope, UUID scopeId) {
		ScopeRef ref = new ScopeRef(scope, scopeId);
		repository.lockScope(scope, scopeId);
		List<UUID> destroyed = repository.destroyAll(scope, scopeId);
		Runnable evict = () -> {
			activeKeys.invalidate(ref);
			keysById.invalidateAll(destroyed);
		};
		evict.run();
		Pending pending = pending();
		pending.active.remove(ref);
		destroyed.forEach(pending.byId::remove);
		afterCommit(evict);
		log.atInfo()
			.addKeyValue("scope", scope)
			.addKeyValue("scopeId", scopeId)
			.addKeyValue("keys", destroyed.size())
			.log("Data keys destroyed (crypto-shredding)");
	}

	private DataKey activeKey(ScopeRef ref) {
		Pending pending = pendingIfAny();
		if (pending != null && pending.active.containsKey(ref)) {
			return pending.active.get(ref);
		}
		DataKey cached = activeKeys.getIfPresent(ref);
		if (cached != null) {
			return cached;
		}
		Optional<StoredKey> stored = repository.findActive(ref.scope(), ref.scopeId());
		if (stored.isPresent()) {
			DataKey key = unwrap(stored.get());
			activeKeys.put(ref, key);
			keysById.put(key.id(), key);
			return key;
		}
		// First value of this scope: create its key. A concurrent creator wins via ON CONFLICT DO NOTHING.
		KeyEncryptionProvider.GeneratedKey generated = keyProvider.generate(ref.scope(), ref.scopeId());
		UUID id = UUID.randomUUID();
		if (repository.insertFirstActive(id, ref.scope(), ref.scopeId(), keyProvider.kekId(), generated.wrapped())) {
			DataKey key = new DataKey(id, ref.scope(), ref.scopeId(), new SecretKeySpec(generated.plaintext(), "AES"));
			Arrays.fill(generated.plaintext(), (byte) 0);
			pending().active.put(ref, key);
			pending().byId.put(id, key);
			afterCommit(() -> {
				activeKeys.put(ref, key);
				keysById.put(id, key);
			});
			log.atInfo().addKeyValue("scope", ref.scope()).addKeyValue("scopeId", ref.scopeId())
				.addKeyValue("keyId", id).log("Data key created");
			return key;
		}
		Arrays.fill(generated.plaintext(), (byte) 0);
		StoredKey winner = repository.findActive(ref.scope(), ref.scopeId())
			.orElseThrow(() -> new IllegalStateException("Active data key disappeared during creation"));
		DataKey key = unwrap(winner);
		activeKeys.put(ref, key);
		keysById.put(key.id(), key);
		return key;
	}

	private DataKey keyById(UUID keyId, EncryptionContext context) {
		Pending pending = pendingIfAny();
		if (pending != null && pending.byId.containsKey(keyId)) {
			return pending.byId.get(keyId);
		}
		DataKey cached = keysById.getIfPresent(keyId);
		if (cached != null) {
			return cached;
		}
		StoredKey stored = repository.findById(keyId)
			.orElseThrow(() -> failure("Unknown data key", context, false, null));
		if (stored.destroyed()) {
			throw failure("Data key destroyed", context, true, null);
		}
		DataKey key;
		try {
			key = unwrap(stored);
		}
		catch (IllegalStateException ex) {
			throw failure("Data key could not be unwrapped", context, false, ex);
		}
		keysById.put(keyId, key);
		return key;
	}

	private DataKey unwrap(StoredKey stored) {
		byte[] plain = keyProvider.unwrap(stored.kekId(), stored.wrappedKey(), stored.scope(), stored.scopeId());
		DataKey key = new DataKey(stored.id(), stored.scope(), stored.scopeId(), new SecretKeySpec(plain, "AES"));
		Arrays.fill(plain, (byte) 0);
		return key;
	}

	private static byte[] header(UUID keyId) {
		return ByteBuffer.allocate(HEADER_BYTES)
			.put(FORMAT_VERSION)
			.putLong(keyId.getMostSignificantBits())
			.putLong(keyId.getLeastSignificantBits())
			.array();
	}

	/** header ‖ "|table|column|rowId" — identifiers cannot contain '|', so the encoding is unambiguous. */
	private static byte[] aad(byte[] header, EncryptionContext context) {
		byte[] location = ("|" + context.table() + "|" + context.column() + "|" + context.rowId())
			.getBytes(StandardCharsets.UTF_8);
		return ByteBuffer.allocate(header.length + location.length).put(header).put(location).array();
	}

	private static DecryptionFailedException failure(String reason, EncryptionContext context, boolean destroyed,
			Throwable cause) {
		// Location only; never plaintext, ciphertext or key material.
		log.atError()
			.addKeyValue("table", context.table())
			.addKeyValue("column", context.column())
			.addKeyValue("rowId", context.rowId())
			.addKeyValue("keyDestroyed", destroyed)
			.log("Field decryption failed: {}", reason);
		return new DecryptionFailedException(reason, destroyed, cause);
	}

	private static void afterCommit(Runnable action) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			action.run();
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				action.run();
			}
		});
	}

	/** Keys created in the current transaction, visible only to it. */
	private Pending pending() {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			return new Pending();
		}
		Pending pending = (Pending) TransactionSynchronizationManager.getResource(this);
		if (pending == null) {
			Pending created = new Pending();
			TransactionSynchronizationManager.bindResource(this, created);
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					TransactionSynchronizationManager.unbindResourceIfPossible(DefaultFieldEncryptionService.this);
				}
			});
			pending = created;
		}
		return pending;
	}

	private Pending pendingIfAny() {
		return (Pending) TransactionSynchronizationManager.getResource(this);
	}

	private static final class Pending {
		final Map<ScopeRef, DataKey> active = new HashMap<>();
		final Map<UUID, DataKey> byId = new HashMap<>();
	}

	record ScopeRef(KeyScope scope, UUID scopeId) {
	}

	record DataKey(UUID id, KeyScope scope, UUID scopeId, SecretKey secret) {
	}
}
