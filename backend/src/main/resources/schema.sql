CREATE TABLE IF NOT EXISTS attendance_records (
    id BIGSERIAL PRIMARY KEY,
    work_date DATE NOT NULL UNIQUE,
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
