package com.homemate.security.crypto.internal;

import com.homemate.security.crypto.KeyScope;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * JDBC access to homemate.data_keys. One ACTIVE key per scope is guaranteed by partial unique indexes; concurrent
 * first use of a scope is resolved with ON CONFLICT DO NOTHING followed by a read.
 */
@Repository
class DataKeyRepository {

	private final JdbcClient jdbc;

	DataKeyRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Optional<StoredKey> findById(UUID id) {
		return jdbc.sql("""
				SELECT id, scope_type, user_id, property_id, kek_id, encrypted_key, status
				FROM homemate.data_keys WHERE id = :id""")
			.param("id", id)
			.query(DataKeyRepository::map)
			.optional();
	}

	Optional<StoredKey> findActive(KeyScope scope, UUID scopeId) {
		return jdbc.sql("SELECT id, scope_type, user_id, property_id, kek_id, encrypted_key, status "
				+ "FROM homemate.data_keys WHERE scope_type = :scope AND " + ownerColumn(scope)
				+ " = :owner AND status = 'ACTIVE'")
			.param("scope", scope.name())
			.param("owner", scopeId)
			.query(DataKeyRepository::map)
			.optional();
	}

	/** Inserts the first ACTIVE key of a scope unless another transaction already did. */
	boolean insertFirstActive(UUID id, KeyScope scope, UUID scopeId, String kekId, byte[] wrappedKey) {
		String owner = ownerColumn(scope);
		int rows = jdbc.sql("INSERT INTO homemate.data_keys (id, scope_type, " + owner
				+ ", key_version, kek_id, encrypted_key) VALUES (:id, :scope, :owner, 1, :kek, :key) "
				+ "ON CONFLICT (" + owner + ") WHERE status = 'ACTIVE' AND scope_type = '" + scope.name()
				+ "' DO NOTHING")
			.param("id", id)
			.param("scope", scope.name())
			.param("owner", scopeId)
			.param("kek", kekId)
			.param("key", wrappedKey)
			.update();
		return rows == 1;
	}

	/** Serializes rotation and destruction of one scope until the transaction ends. */
	void lockScope(KeyScope scope, UUID scopeId) {
		jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))")
			.param("key", "data_keys|" + scope.name() + "|" + scopeId)
			.query(Object.class)
			.single();
	}

	/** Retires the active key (call lockScope first) and inserts the next version as ACTIVE. Returns the retired key id. */
	Optional<UUID> rotate(UUID newId, KeyScope scope, UUID scopeId, String kekId, byte[] wrappedKey) {
		String owner = ownerColumn(scope);
		Optional<UUID> retired = jdbc.sql("UPDATE homemate.data_keys SET status = 'RETIRED', updated_at = now(), "
				+ "version = version + 1 WHERE scope_type = :scope AND " + owner
				+ " = :owner AND status = 'ACTIVE' RETURNING id")
			.param("scope", scope.name())
			.param("owner", scopeId)
			.query(UUID.class)
			.optional();
		jdbc.sql("INSERT INTO homemate.data_keys (id, scope_type, " + owner
				+ ", key_version, kek_id, encrypted_key) SELECT :id, :scope, :owner, "
				+ "COALESCE(MAX(key_version), 0) + 1, :kek, :key FROM homemate.data_keys "
				+ "WHERE scope_type = :scope AND " + owner + " = :owner")
			.param("id", newId)
			.param("scope", scope.name())
			.param("owner", scopeId)
			.param("kek", kekId)
			.param("key", wrappedKey)
			.update();
		return retired;
	}

	/** Crypto-shredding: removes the wrapped key material of every key of the scope. Returns the key ids. */
	List<UUID> destroyAll(KeyScope scope, UUID scopeId) {
		return jdbc.sql("UPDATE homemate.data_keys SET status = 'DESTROYED', encrypted_key = NULL, "
				+ "destroyed_at = now(), updated_at = now(), version = version + 1 WHERE scope_type = :scope AND "
				+ ownerColumn(scope) + " = :owner AND status <> 'DESTROYED' RETURNING id")
			.param("scope", scope.name())
			.param("owner", scopeId)
			.query(UUID.class)
			.list();
	}

	private static String ownerColumn(KeyScope scope) {
		return scope == KeyScope.USER ? "user_id" : "property_id";
	}

	private static StoredKey map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
		KeyScope scope = KeyScope.valueOf(rs.getString("scope_type"));
		UUID owner = rs.getObject(scope == KeyScope.USER ? "user_id" : "property_id", UUID.class);
		return new StoredKey(rs.getObject("id", UUID.class), scope, owner, rs.getString("kek_id"),
				rs.getBytes("encrypted_key"), rs.getString("status"));
	}

	record StoredKey(UUID id, KeyScope scope, UUID scopeId, String kekId, byte[] wrappedKey, String status) {

		boolean destroyed() {
			return "DESTROYED".equals(status);
		}
	}
}
