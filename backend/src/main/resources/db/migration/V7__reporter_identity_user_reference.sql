-- Reporter identity storage model change (sprint-change-proposal-2026-06-17):
-- store an encrypted reference to the citizen account (encrypted_user_id) instead of a
-- per-field PII snapshot. Current contact is resolved from `users` on an authorized,
-- audited decrypt (Story 3.2). Destructive alter is safe: no production data, and demo
-- seeds do not populate reporter_identities.

ALTER TABLE reporter_identities DROP COLUMN encrypted_full_name;
ALTER TABLE reporter_identities DROP COLUMN encrypted_phone_number;
ALTER TABLE reporter_identities DROP COLUMN encrypted_email;
ALTER TABLE reporter_identities DROP COLUMN encrypted_address;
ALTER TABLE reporter_identities DROP COLUMN is_anonymous;

ALTER TABLE reporter_identities ADD COLUMN encrypted_user_id BYTEA NOT NULL;
