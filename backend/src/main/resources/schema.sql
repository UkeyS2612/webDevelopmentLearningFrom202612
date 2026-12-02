-- pgcrypto 拡張（氏名・ふりがなの対称暗号化に使用）
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- =============================================================================
-- 1. 権限グループマスター (role_groups)
-- =============================================================================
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

-- =============================================================================
-- 2. 社員マスター (users)
--    ※ 初期ユーザー投入はアプリ起動時に UserDataInitializer が実行する
-- =============================================================================
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name_encrypted BYTEA NOT NULL,
    name_kana_encrypted BYTEA NOT NULL,
    name_hmac VARCHAR(64) NOT NULL,
    name_prefix_hmac VARCHAR(64) NOT NULL,
    login_id VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255),
    role_group_id BIGINT NOT NULL REFERENCES role_groups(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_name_hmac
    ON users (name_hmac);

CREATE INDEX IF NOT EXISTS idx_users_name_prefix_hmac
    ON users (name_prefix_hmac);

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_login_id
    ON users (login_id);

-- =============================================================================
-- 3. 勤怠実績 (attendance_records)
-- =============================================================================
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

CREATE UNIQUE INDEX IF NOT EXISTS uq_attendance_records_user_work_date
    ON attendance_records (user_id, work_date);

-- =============================================================================
-- テーブル・カラムコメント
-- =============================================================================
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
