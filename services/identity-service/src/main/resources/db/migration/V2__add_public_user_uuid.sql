-- Add a stable public UUID without changing the internal BIGINT primary key.
ALTER TABLE users
    ADD COLUMN public_id UUID;

-- Backfill every existing account before enforcing NOT NULL.
UPDATE users
SET public_id = gen_random_uuid()
WHERE public_id IS NULL;

ALTER TABLE users
    ALTER COLUMN public_id SET DEFAULT gen_random_uuid(),
    ALTER COLUMN public_id SET NOT NULL;

ALTER TABLE users
    ADD CONSTRAINT uk_users_public_id UNIQUE (public_id);
