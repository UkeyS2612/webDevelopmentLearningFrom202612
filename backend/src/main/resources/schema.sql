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
    name_kana_encrypted BYTEA,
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
    ADD COLUMN IF NOT EXISTS name_kana_encrypted BYTEA;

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
    DROP COLUMN IF EXISTS name;

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_name_hmac
    ON users (name_hmac);

CREATE INDEX IF NOT EXISTS idx_users_name_prefix_hmac
    ON users (name_prefix_hmac);

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_login_id
    ON users (login_id);

INSERT INTO users (name_encrypted, name_kana_encrypted, name_hmac, name_prefix_hmac, login_id, role_group_id)
VALUES
    (
        pgp_sym_encrypt('管理太郎', 'kintai-dev-secret-key'),
        pgp_sym_encrypt('かんりたろう', 'kintai-dev-secret-key'),
        encode(hmac(convert_to('管理太郎', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        encode(hmac(convert_to('かん', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        'admin',
        (SELECT id FROM role_groups WHERE code = 'ADMIN' LIMIT 1)
    ),
    (
        pgp_sym_encrypt('一般花子', 'kintai-dev-secret-key'),
        pgp_sym_encrypt('いっぱんはなこ', 'kintai-dev-secret-key'),
        encode(hmac(convert_to('一般花子', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        encode(hmac(convert_to('いっ', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
        'user',
        (SELECT id FROM role_groups WHERE code = 'ADMIN' LIMIT 1)
    )
ON CONFLICT DO NOTHING;

UPDATE users
SET name_kana_encrypted = pgp_sym_encrypt('かんりたろう', 'kintai-dev-secret-key'),
    name_prefix_hmac = encode(hmac(convert_to('かん', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex')
WHERE login_id = 'admin'
  AND name_kana_encrypted IS NULL;

UPDATE users
SET name_kana_encrypted = pgp_sym_encrypt('いっぱんはなこ', 'kintai-dev-secret-key'),
    name_prefix_hmac = encode(hmac(convert_to('いっ', 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex')
WHERE login_id = 'user'
  AND name_kana_encrypted IS NULL;

UPDATE users
SET name_kana_encrypted = pgp_sym_encrypt('', 'kintai-dev-secret-key')
WHERE name_kana_encrypted IS NULL;

WITH pw AS (
    SELECT crypt('pass1234', gen_salt('bf')) AS hash
),
names AS (
    SELECT
        gs.n,
        (ARRAY['佐藤','鈴木','高橋','田中','伊藤','渡辺','山本','中村','小林','加藤','吉田','山田','佐々木','山口','松本','井上','木村','林','斎藤','清水'])[((gs.n - 1) % 20) + 1]
            || ' '
            || (ARRAY['蓮','陽菜','翔太','美咲','健太','花子','大輔','彩','陸','結衣','拓海','さくら','悠人','真由','翼','栞','颯太','凛','太郎','愛','直樹','優衣','和也','遥','亮'])[(((gs.n - 1) / 20) % 25) + 1] AS full_name,
        (ARRAY['さとう','すずき','たかはし','たなか','いとう','わたなべ','やまもと','なかむら','こばやし','かとう','よしだ','やまだ','ささき','やまぐち','まつもと','いのうえ','きむら','はやし','さいとう','しみず'])[((gs.n - 1) % 20) + 1]
            || (ARRAY['れん','ひな','しょうた','みさき','けんた','はなこ','だいすけ','あや','りく','ゆい','たくみ','さくら','ゆうと','まゆ','つばさ','しおり','そうた','りん','たろう','あい','なおき','ゆい','かずや','はるか','りょう'])[(((gs.n - 1) / 20) % 25) + 1] AS full_kana
    FROM generate_series(1, 500) AS gs(n)
)
INSERT INTO users (name_encrypted, name_kana_encrypted, name_hmac, name_prefix_hmac, login_id, password_hash, role_group_id)
SELECT
    pgp_sym_encrypt(names.full_name, 'kintai-dev-secret-key'),
    pgp_sym_encrypt(names.full_kana, 'kintai-dev-secret-key'),
    encode(hmac(convert_to(regexp_replace(names.full_name, '\s+', '', 'g'), 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
    encode(hmac(convert_to(left(names.full_kana, 2), 'UTF8'), convert_to('kintai-dev-hmac-key', 'UTF8'), 'sha256'), 'hex'),
    'demo' || lpad(names.n::text, 3, '0'),
    pw.hash,
    (SELECT id FROM role_groups WHERE code = 'GENERAL' LIMIT 1)
FROM names, pw
ON CONFLICT DO NOTHING;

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
    ALTER COLUMN name_kana_encrypted SET NOT NULL;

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
    work_location_type VARCHAR(30),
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

-- 有給休暇・欠勤時は在宅区分を不要（NULL）とするためのマイグレーション
ALTER TABLE attendance_records
    ALTER COLUMN work_location_type DROP NOT NULL;

UPDATE attendance_records
SET work_location_type = NULL
WHERE attendance_type IN ('有給休暇', '欠勤')
  AND work_location_type IS NOT NULL;

COMMENT ON TABLE role_groups IS '権限グループマスター';
COMMENT ON COLUMN role_groups.id IS '権限グループID';
COMMENT ON COLUMN role_groups.code IS '権限グループコード';
COMMENT ON COLUMN role_groups.name IS '権限グループ名';
COMMENT ON COLUMN role_groups.can_view_all IS '全社員閲覧可否フラグ';
COMMENT ON COLUMN role_groups.created_at IS '作成日時';

COMMENT ON TABLE users IS '社員マスター';
COMMENT ON COLUMN users.id IS '社員ID';
COMMENT ON COLUMN users.name_encrypted IS '氏名（暗号化）';
COMMENT ON COLUMN users.name_kana_encrypted IS 'ふりがな（暗号化）';
COMMENT ON COLUMN users.name_hmac IS '氏名HMAC（重複チェック用）';
COMMENT ON COLUMN users.name_prefix_hmac IS 'ふりがな先頭2文字HMAC（検索用）';
COMMENT ON COLUMN users.login_id IS 'ログインID';
COMMENT ON COLUMN users.password_hash IS 'パスワードハッシュ';
COMMENT ON COLUMN users.role_group_id IS '権限グループID';
COMMENT ON COLUMN users.created_at IS '作成日時';

COMMENT ON TABLE attendance_records IS '勤怠実績';
COMMENT ON COLUMN attendance_records.id IS '勤怠ID';
COMMENT ON COLUMN attendance_records.user_id IS '社員ID';
COMMENT ON COLUMN attendance_records.work_date IS '勤務日';
COMMENT ON COLUMN attendance_records.start_time IS '開始時刻';
COMMENT ON COLUMN attendance_records.end_time IS '終了時刻';
COMMENT ON COLUMN attendance_records.end_date IS '終了日付';
COMMENT ON COLUMN attendance_records.break_minutes IS '休憩時間（分）';
COMMENT ON COLUMN attendance_records.late_night_break_minutes IS '深夜休憩時間（分）';
COMMENT ON COLUMN attendance_records.attendance_type IS '勤怠区分';
COMMENT ON COLUMN attendance_records.work_location_type IS '在宅区分';
COMMENT ON COLUMN attendance_records.remarks IS '備考';
COMMENT ON COLUMN attendance_records.created_at IS '作成日時';
COMMENT ON COLUMN attendance_records.updated_at IS '更新日時';
