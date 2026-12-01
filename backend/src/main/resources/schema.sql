CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    login_id VARCHAR(100) UNIQUE,
    password_hash VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS login_id VARCHAR(100);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);

INSERT INTO users (name, login_id)
VALUES ('管理太郎', 'admin'), ('一般花子', 'user')
ON CONFLICT (name) DO NOTHING;

UPDATE users
SET login_id = 'admin'
WHERE name = '管理太郎' AND login_id IS NULL;

UPDATE users
SET login_id = 'user'
WHERE name = '一般花子' AND login_id IS NULL;

UPDATE users
SET login_id = 'user' || id
WHERE login_id IS NULL;

ALTER TABLE users
    ALTER COLUMN login_id SET NOT NULL;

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
SET user_id = (SELECT id FROM users WHERE name = '管理太郎' LIMIT 1)
WHERE user_id IS NULL;

ALTER TABLE attendance_records
    ALTER COLUMN user_id SET NOT NULL;

ALTER TABLE attendance_records
    DROP CONSTRAINT IF EXISTS attendance_records_work_date_key;

CREATE UNIQUE INDEX IF NOT EXISTS uq_attendance_records_user_work_date
    ON attendance_records (user_id, work_date);
