-- ADR-018: the first encrypted value of a new user or property creates its data key, and the owner row's
-- NOT NULL encrypted columns need that ciphertext before the row can be inserted. Deferring the owner
-- foreign keys to commit lets the application insert the data key first and the owner row second in one
-- transaction. Integrity is unchanged: a data key without an owner row still fails at commit.
ALTER TABLE data_keys ALTER CONSTRAINT data_keys_user_id_fkey DEFERRABLE INITIALLY DEFERRED;
ALTER TABLE data_keys ALTER CONSTRAINT data_keys_property_id_fkey DEFERRABLE INITIALLY DEFERRED;
