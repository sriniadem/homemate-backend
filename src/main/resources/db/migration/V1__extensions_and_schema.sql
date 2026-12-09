-- HomeMate v1.0 baseline. Reconstructed from DATA_DICTIONARY.md (authoritative column definitions).
-- Flyway creates schema "homemate" (createSchemas=true) and sets it as default schema / search_path.
-- pgvector must be enabled by an authorized migration role (superuser in local Docker; rds_superuser on RDS).

CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;

CREATE SCHEMA IF NOT EXISTS homemate;
REVOKE ALL ON SCHEMA homemate FROM PUBLIC;
