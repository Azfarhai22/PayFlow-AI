-- Ensure fresh databases have the pre-existing users table before adding public_id.
-- Existing installations keep all rows and retain their BIGINT primary keys.
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS public_id UUID;

UPDATE users
SET public_id = gen_random_uuid()
WHERE public_id IS NULL;

ALTER TABLE users
    ALTER COLUMN public_id SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_users_public_id
    ON users (public_id);

ALTER TABLE users
    ALTER COLUMN public_id SET DEFAULT gen_random_uuid();
