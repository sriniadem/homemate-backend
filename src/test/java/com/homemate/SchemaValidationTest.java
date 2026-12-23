package com.homemate;

import static org.assertj.core.api.Assertions.assertThat;

import com.homemate.common.persistence.ColumnTypes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The context starts against the Flyway-migrated schema with Hibernate ddl-auto=validate; the probe entity proves
 * that a byte[] mapping validates against an encrypted_value (domain over bytea) column.
 */
class SchemaValidationTest extends IntegrationTest {

	@Autowired
	JdbcClient jdbc;

	@Test
	void allMigrationsAreApplied() {
		List<String> versions = jdbc.sql("""
				SELECT version FROM homemate.flyway_schema_history
				WHERE success AND version IS NOT NULL ORDER BY installed_rank""").query(String.class).list();
		assertThat(versions).hasSize(29).endsWith("29");
	}

	@Test
	void dataKeyOwnerForeignKeysAreDeferred() {
		List<String> constraints = jdbc.sql("""
				SELECT conname FROM pg_constraint
				WHERE conrelid = 'homemate.data_keys'::regclass AND contype = 'f'
				  AND condeferrable AND condeferred ORDER BY conname""").query(String.class).list();
		assertThat(constraints).containsExactly("data_keys_property_id_fkey", "data_keys_user_id_fkey");
	}

	/** Test-only mapping; real user entities arrive with the user module in Step 7. */
	@Entity
	@Table(name = "users")
	static class EncryptedValueProbe {

		@Id
		UUID id;

		@Column(name = "email_encrypted", columnDefinition = ColumnTypes.ENCRYPTED_VALUE)
		byte[] emailEncrypted;
	}
}
