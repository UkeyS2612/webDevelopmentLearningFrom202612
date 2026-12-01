CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS role_groups (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(50) NOT NULL UNIQUE,
    can_view_all BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO role_groups (code, name, can_view_all)
VALUES
    ('ADMIN', '管理者', TRUE),
    ('GENERAL', '一般', FALSE)
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name_encrypted BYTEA,
    name_hmac VARCHAR(64),
    name_prefix_hmac VARCHAR(64),
    login_id VARCHAR(100) UNIQUE,
    password_hash VARCHAR(255),
    role_group_id BIGINT REFERENCES role_groups(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS name_encrypted BYTEA;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS name_hmac VARCHAR(64);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS name_prefix_hmac VARCHAR(64);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS login_id VARCHAR(100);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS role_group_id BIGINT REFERENCES role_groups(id);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS name VARCHAR(100);

UPDATE users
SET name_encrypted = pgp_sym_encrypt(name, 'kintai-dev-secret-key'),
    name_hmac = encode(hmac(convert_to(regexp_replace(name, '\s+', '', 'g'), 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
    name_prefix_hmac = encode(hmac(convert_to(left(regexp_replace(name, '\s+', '', 'g'), 2), 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex')
WHERE name_encrypted IS NULL
  AND name IS NOT NULL;

ALTER TABLE users
    DROP COLUMN IF EXISTS name;

INSERT INTO users (name_encrypted, name_hmac, name_prefix_hmac, login_id, role_group_id)
VALUES
    (
        pgp_sym_encrypt('管理太郎', 'kintai-dev-secret-key'),
        encode(hmac(convert_to('管理太郎', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        encode(hmac(convert_to('管理', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        'admin',
        (SELECT id FROM role_groups WHERE code = 'ADMIN' LIMIT 1)
    ),
    (
        pgp_sym_encrypt('一般花子', 'kintai-dev-secret-key'),
        encode(hmac(convert_to('一般花子', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        encode(hmac(convert_to('一般', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        'user',
        (SELECT id FROM role_groups WHERE code = 'GENERAL' LIMIT 1)
    )
ON CONFLICT (login_id) DO NOTHING;

UPDATE users
SET role_group_id = (SELECT id FROM role_groups WHERE code = 'ADMIN' LIMIT 1)
WHERE login_id = 'admin' AND role_group_id IS NULL;

UPDATE users
SET role_group_id = (SELECT id FROM role_groups WHERE code = 'GENERAL' LIMIT 1)
WHERE role_group_id IS NULL;

UPDATE users
SET login_id = 'user' || id
WHERE login_id IS NULL;

ALTER TABLE users
    ALTER COLUMN name_encrypted SET NOT NULL;

ALTER TABLE users
    ALTER COLUMN name_hmac SET NOT NULL;

ALTER TABLE users
    ALTER COLUMN name_prefix_hmac SET NOT NULL;

ALTER TABLE users
    ALTER COLUMN login_id SET NOT NULL;

ALTER TABLE users
    ALTER COLUMN role_group_id SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_name_hmac
    ON users (name_hmac);

CREATE INDEX IF NOT EXISTS idx_users_name_prefix_hmac
    ON users (name_prefix_hmac);

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_login_id
    ON users (login_id);

CREATE TABLE IF NOT EXISTS attendance_records (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    work_date DATE NOT NULL,
    start_time TIME,
    end_time TIME,
    end_date DATE,
    break_minutes INTEGER NOT NULL DEFAULT 0,
    late_night_break_minutes INTEGER NOT NULL DEFAULT 0,
    attendance_type VARCHAR(30) NOT NULL,
    work_location_type VARCHAR(30) NOT NULL,
    remarks TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE attendance_records
    ADD COLUMN IF NOT EXISTS user_id BIGINT REFERENCES users(id);

UPDATE attendance_records
SET user_id = (SELECT id FROM users WHERE login_id = 'admin' LIMIT 1)
WHERE user_id IS NULL;

ALTER TABLE attendance_records
    ALTER COLUMN user_id SET NOT NULL;

ALTER TABLE attendance_records
    DROP CONSTRAINT IF EXISTS attendance_records_work_date_key;

CREATE UNIQUE INDEX IF NOT EXISTS uq_attendance_records_user_work_date
    ON attendance_records (user_id, work_date);
