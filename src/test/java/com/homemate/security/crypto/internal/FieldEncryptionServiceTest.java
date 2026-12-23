package com.homemate.security.crypto.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homemate.IntegrationTest;
import com.homemate.security.crypto.BlindIndexService;
import com.homemate.security.crypto.DataKeyManagement;
import com.homemate.security.crypto.DecryptionFailedException;
import com.homemate.security.crypto.EncryptionContext;
import com.homemate.security.crypto.FieldEncryptionService;
import com.homemate.security.crypto.KeyScope;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * ADR-018 behaviour against a real PostgreSQL schema. Writes are committed (not rolled back) because the
 * deferred data-key foreign keys are only checked at commit; every test uses fresh random ids.
 */
class FieldEncryptionServiceTest extends IntegrationTest {

	@Autowired
	FieldEncryptionService encryption;

	@Autowired
	DataKeyManagement keys;

	@Autowired
	BlindIndexService blindIndex;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	TransactionTemplate tx;

	@Test
	void roundTripUsesTheDocumentedFormat() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "display_name_encrypted", userId);

		byte[] first = tx.execute(s -> encryption.encrypt("Jamie Rivera", context));
		byte[] second = tx.execute(s -> encryption.encrypt("Jamie Rivera", context));

		assertThat(first[0]).isEqualTo((byte) 0x01);
		assertThat(first).hasSize(45 + "Jamie Rivera".length());
		assertThat(first).isNotEqualTo(second);
		assertThat(keyId(first)).isEqualTo(activeKeyId(KeyScope.USER, userId));
		assertThat(encryption.decrypt(first, context)).isEqualTo("Jamie Rivera");
		assertThat(encryption.decrypt(second, context)).isEqualTo("Jamie Rivera");
	}

	@Test
	void unicodeAndEmptyValuesRoundTrip() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "display_name_encrypted", userId);
		for (String value : List.of("", "José Ñúñez 🏠", "x".repeat(10_000))) {
			byte[] ciphertext = tx.execute(s -> encryption.encrypt(value, context));
			assertThat(encryption.decrypt(ciphertext, context)).isEqualTo(value);
		}
	}

	@Test
	void ciphertextIsBoundToTableColumnAndRow() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "display_name_encrypted", userId);
		byte[] ciphertext = tx.execute(s -> encryption.encrypt("secret", context));

		assertDecryptFails(ciphertext, EncryptionContext.user(userId, "users", "email_encrypted", userId));
		assertDecryptFails(ciphertext, EncryptionContext.user(userId, "devices", "display_name_encrypted", userId));
		assertDecryptFails(ciphertext,
				EncryptionContext.user(userId, "users", "display_name_encrypted", UUID.randomUUID()));
	}

	@Test
	void anotherOwnersContextCannotDecrypt() {
		UUID owner = committedUser();
		UUID other = committedUser();
		byte[] ciphertext = tx.execute(
				s -> encryption.encrypt("secret", EncryptionContext.user(owner, "users", "email_encrypted", owner)));

		assertDecryptFails(ciphertext, EncryptionContext.user(other, "users", "email_encrypted", owner));
		assertDecryptFails(ciphertext, EncryptionContext.property(owner, "users", "email_encrypted", owner));
	}

	@Test
	void tamperedOrMalformedCiphertextIsRejected() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "email_encrypted", userId);
		byte[] ciphertext = tx.execute(s -> encryption.encrypt("owner@example.com", context));

		byte[] tampered = ciphertext.clone();
		tampered[tampered.length - 1] ^= 0x01;
		assertDecryptFails(tampered, context);

		byte[] wrongVersion = ciphertext.clone();
		wrongVersion[0] = 0x02;
		assertDecryptFails(wrongVersion, context);

		assertDecryptFails(new byte[44], context);

		byte[] unknownKey = ciphertext.clone();
		ByteBuffer.wrap(unknownKey, 1, 16).putLong(1L).putLong(2L);
		assertDecryptFails(unknownKey, context);
	}

	@Test
	void rotationKeepsOldValuesReadableAndUsesTheNewKey() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "email_encrypted", userId);
		byte[] before = tx.execute(s -> encryption.encrypt("before", context));

		tx.executeWithoutResult(s -> keys.rotate(KeyScope.USER, userId));
		byte[] after = tx.execute(s -> encryption.encrypt("after", context));

		assertThat(keyId(after)).isNotEqualTo(keyId(before)).isEqualTo(activeKeyId(KeyScope.USER, userId));
		assertThat(encryption.decrypt(before, context)).isEqualTo("before");
		assertThat(encryption.decrypt(after, context)).isEqualTo("after");
		assertThat(jdbc.sql("""
				SELECT key_version || ':' || status FROM homemate.data_keys
				WHERE user_id = :u ORDER BY key_version""").param("u", userId).query(String.class).list())
			.containsExactly("1:RETIRED", "2:ACTIVE");
	}

	@Test
	void destroyedKeysMakeValuesPermanentlyUnreadable() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "email_encrypted", userId);
		byte[] ciphertext = tx.execute(s -> encryption.encrypt("owner@example.com", context));
		assertThat(encryption.decrypt(ciphertext, context)).isEqualTo("owner@example.com");

		tx.executeWithoutResult(s -> keys.destroy(KeyScope.USER, userId));

		assertThatThrownBy(() -> encryption.decrypt(ciphertext, context))
			.isInstanceOfSatisfying(DecryptionFailedException.class, ex -> assertThat(ex.keyDestroyed()).isTrue());
		assertThat(jdbc.sql("SELECT count(*) FROM homemate.data_keys WHERE user_id = :u AND encrypted_key IS NULL")
			.param("u", userId)
			.query(Integer.class)
			.single()).isEqualTo(1);
	}

	@Test
	void newPropertyAndItsKeyAreCreatedInOneTransaction() {
		UUID propertyId = UUID.randomUUID();
		EncryptionContext name = EncryptionContext.property(propertyId, "properties", "name_encrypted", propertyId);

		tx.executeWithoutResult(s -> {
			byte[] ciphertext = encryption.encrypt("Lake House", name);
			jdbc.sql("""
					INSERT INTO homemate.properties (id, property_type, name_encrypted)
					VALUES (:id, 'SINGLE_FAMILY', :name)""")
				.param("id", propertyId)
				.param("name", ciphertext)
				.update();
		});

		byte[] stored = jdbc.sql("SELECT name_encrypted FROM homemate.properties WHERE id = :id")
			.param("id", propertyId)
			.query(byte[].class)
			.single();
		assertThat(encryption.decrypt(stored, name)).isEqualTo("Lake House");
	}

	@Test
	void keyOfARolledBackTransactionIsNeverReused() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "email_encrypted", userId);

		byte[] lost = tx.execute(s -> {
			byte[] ciphertext = encryption.encrypt("first", context);
			s.setRollbackOnly();
			return ciphertext;
		});
		byte[] kept = tx.execute(s -> encryption.encrypt("second", context));

		assertThat(keyId(kept)).isNotEqualTo(keyId(lost)).isEqualTo(activeKeyId(KeyScope.USER, userId));
		assertThat(encryption.decrypt(kept, context)).isEqualTo("second");
		assertDecryptFails(lost, context);
	}

	@Test
	void deferredForeignKeyStillRejectsAKeyWithoutOwner() {
		UUID missingUser = UUID.randomUUID();
		assertThatThrownBy(() -> tx.executeWithoutResult(s -> encryption
			.encrypt("orphan", EncryptionContext.user(missingUser, "users", "email_encrypted", missingUser))))
			.hasMessageContaining("data_keys_user_id_fkey");
	}

	@Test
	void concurrentFirstUseCreatesExactlyOneActiveKey() throws Exception {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "email_encrypted", userId);
		int threads = 6;
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			List<Future<byte[]>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				Callable<byte[]> task = () -> {
					start.await();
					return tx.execute(s -> encryption.encrypt("value", context));
				};
				results.add(pool.submit(task));
			}
			start.countDown();
			for (Future<byte[]> result : results) {
				byte[] ciphertext = result.get();
				assertThat(encryption.decrypt(ciphertext, context)).isEqualTo("value");
				assertThat(keyId(ciphertext)).isEqualTo(activeKeyId(KeyScope.USER, userId));
			}
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(jdbc.sql("SELECT count(*) FROM homemate.data_keys WHERE user_id = :u")
			.param("u", userId)
			.query(Integer.class)
			.single()).isEqualTo(1);
	}

	@Test
	void oversizedPlaintextIsRejected() {
		UUID userId = committedUser();
		EncryptionContext context = EncryptionContext.user(userId, "users", "email_encrypted", userId);
		assertThatThrownBy(
				() -> encryption.encrypt("x".repeat(FieldEncryptionService.MAX_PLAINTEXT_BYTES + 1), context))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void blindIndexIsDeterministicAndSeparatedByPurpose() {
		byte[] a = blindIndex.index("push_token", "ExponentPushToken[abc]");
		assertThat(a).hasSize(32).isEqualTo(blindIndex.index("push_token", "ExponentPushToken[abc]"));
		assertThat(a).isNotEqualTo(blindIndex.index("push_token", "ExponentPushToken[abd]"));
		assertThat(a).isNotEqualTo(blindIndex.index("other_purpose", "ExponentPushToken[abc]"));
		assertThatThrownBy(() -> blindIndex.index("Bad Purpose", "x")).isInstanceOf(IllegalArgumentException.class);
	}

	private void assertDecryptFails(byte[] ciphertext, EncryptionContext context) {
		assertThatThrownBy(() -> encryption.decrypt(ciphertext, context))
			.isInstanceOf(DecryptionFailedException.class)
			.satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("secret", "owner@example.com"));
	}

	private UUID committedUser() {
		UUID id = UUID.randomUUID();
		jdbc.sql("INSERT INTO homemate.users (id, issuer, subject) VALUES (:id, 'test', :subject)")
			.param("id", id)
			.param("subject", id.toString())
			.update();
		return id;
	}

	private UUID activeKeyId(KeyScope scope, UUID owner) {
		String column = scope == KeyScope.USER ? "user_id" : "property_id";
		return jdbc.sql("SELECT id FROM homemate.data_keys WHERE status = 'ACTIVE' AND " + column + " = :o")
			.param("o", owner)
			.query(UUID.class)
			.single();
	}

	private static UUID keyId(byte[] ciphertext) {
		ByteBuffer buffer = ByteBuffer.wrap(ciphertext, 1, 16);
		return new UUID(buffer.getLong(), buffer.getLong());
	}
}
