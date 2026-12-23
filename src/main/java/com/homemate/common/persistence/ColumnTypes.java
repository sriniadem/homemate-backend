package com.homemate.common.persistence;

/**
 * Column definitions for JPA mappings of custom PostgreSQL types, used only so that Hibernate's
 * {@code ddl-auto=validate} accepts them (Flyway owns the schema; Hibernate never generates DDL).
 */
public final class ColumnTypes {

	/**
	 * ADR-018 ciphertext column (domain over bytea), mapped as {@code byte[]}:
	 * {@code @Column(name = "name_encrypted", columnDefinition = ColumnTypes.ENCRYPTED_VALUE)}.
	 * The PostgreSQL driver reports domains as schema-qualified DISTINCT types, so the name must match exactly.
	 * Values are produced and read only through FieldEncryptionService.
	 */
	public static final String ENCRYPTED_VALUE = "\"homemate\".\"encrypted_value\"";

	private ColumnTypes() {
	}
}
