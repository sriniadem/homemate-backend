-- Regenerates docs/04-database/DATA_DICTIONARY.md from the live schema. Run from the homemate-backend folder after migrating:
--   Get-Content -Raw docs/04-database/tools/generate-data-dictionary.sql | docker compose exec -T db psql -U homemate_dev -d homemate -At -v ON_ERROR_STOP=1 -c "SET search_path = homemate, public;" -f - | Where-Object { $_ -ne 'SET' } | Set-Content -Encoding utf8 docs/04-database/DATA_DICTIONARY.md

WITH t AS (
  SELECT c.oid, c.relname
  FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
  WHERE n.nspname = 'homemate' AND c.relkind = 'r' AND c.relname <> 'flyway_schema_history'
),
cols AS (
  SELECT a.attrelid, string_agg(
           '    ' || a.attname || ' ' || format_type(a.atttypid, a.atttypmod)
           || CASE WHEN a.attnotnull THEN ' NOT NULL' ELSE '' END
           || COALESCE(' DEFAULT ' || pg_get_expr(d.adbin, d.adrelid), ''),
           E',\n' ORDER BY a.attnum) AS body
  FROM pg_attribute a
  LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
  WHERE a.attnum > 0 AND NOT a.attisdropped
  GROUP BY a.attrelid
),
cons AS (
  SELECT conrelid, string_agg('    ' || pg_get_constraintdef(oid), E',\n'
           ORDER BY CASE contype WHEN 'p' THEN 1 WHEN 'u' THEN 2 WHEN 'f' THEN 3 ELSE 4 END, conname) AS body
  FROM pg_constraint WHERE contype IN ('p','u','f','c')
  GROUP BY conrelid
),
idx AS (
  SELECT i.indrelid, string_agg(pg_get_indexdef(i.indexrelid), E';\n' ORDER BY ic.relname) || ';' AS body
  FROM pg_index i JOIN pg_class ic ON ic.oid = i.indexrelid
  WHERE NOT i.indisprimary AND NOT EXISTS (SELECT 1 FROM pg_constraint k WHERE k.conindid = i.indexrelid)
  GROUP BY i.indrelid
)
SELECT E'# HomeMate physical data dictionary\n'
    || E'Generated from the live schema (Flyway). Migrations in `src/main/resources/db/migration/` are authoritative; regenerate this file after each migration.\n\n'
    || E'Columns ending in `_encrypted` use domain `encrypted_value` and hold FieldEncryptionService ciphertext (ADR-018, architecture section 7.1).\n\n'
    || E'## Domain encrypted_value\n```sql\n'
    || (SELECT 'CREATE DOMAIN encrypted_value AS bytea ' || pg_get_constraintdef(oid) || ';'
          FROM pg_constraint WHERE contypid = 'homemate.encrypted_value'::regtype)
    || E'\n```\n'
    || string_agg(
         E'\n## ' || t.relname || E'\n```sql\n'
         || cols.body
         || COALESCE(E',\n' || cons.body, '')
         || COALESCE(E'\n-- indexes\n' || idx.body, '')
         || E'\n```\n', '' ORDER BY t.oid)
FROM t
JOIN cols ON cols.attrelid = t.oid
LEFT JOIN cons ON cons.conrelid = t.oid
LEFT JOIN idx ON idx.indrelid = t.oid;
