-- Add a stable public UUID without changing the internal BIGINT primary key.
-- Existing rows are backfilled in place; refresh_tokens.user_id remains a BIGINT FK.

ALTER TABLE users
    ADD COLUMN public_id UUID;

UPDATE users
SET public_id = gen_random_uuid()
WHERE public_id IS NULL;

ALTER TABLE users
    ALTER COLUMN public_id SET DEFAULT gen_random_uuid();

ALTER TABLE users
    ALTER COLUMN public_id SET NOT NULL;

ALTER TABLE users
    ADD CONSTRAINT uk_users_public_id UNIQUE (public_id);
