CREATE TABLE users (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL CHECK (role IN ('LECTURER', 'COORDINATOR', 'STUDENT', 'ADMIN'))
);

CREATE TABLE campuses (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    address VARCHAR(300) NOT NULL
);

CREATE TABLE rooms (
    id VARCHAR(64) PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    campus_id VARCHAR(64) NOT NULL REFERENCES campuses(id),
    building VARCHAR(100) NOT NULL,
    floor VARCHAR(64) NOT NULL,
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE room_features (
    id VARCHAR(64) PRIMARY KEY,
    room_id VARCHAR(64) NOT NULL REFERENCES rooms(id) ON DELETE CASCADE,
    feature_code VARCHAR(64) NOT NULL,
    feature_label VARCHAR(150) NOT NULL,
    UNIQUE (room_id, feature_code)
);

CREATE TABLE classes (
    id VARCHAR(64) PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL
);

CREATE TABLE enrollments (
    id VARCHAR(64) PRIMARY KEY,
    class_id VARCHAR(64) NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    student_id VARCHAR(64) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE (class_id, student_id)
);

CREATE TABLE sessions (
    id VARCHAR(64) PRIMARY KEY,
    class_id VARCHAR(64) NOT NULL REFERENCES classes(id),
    lecturer_id VARCHAR(64) NOT NULL REFERENCES users(id),
    room_id VARCHAR(64) NOT NULL REFERENCES rooms(id),
    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    CHECK (end_time > start_time)
);

CREATE TABLE change_requests (
    id VARCHAR(64) PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL REFERENCES sessions(id),
    requester_id VARCHAR(64) NOT NULL REFERENCES users(id),
    reason VARCHAR(500) NOT NULL,
    student_count INTEGER NOT NULL CHECK (student_count > 0),
    required_features_json TEXT NOT NULL DEFAULT '[]',
    status VARCHAR(32) NOT NULL CHECK (status IN ('PENDING', 'NEEDS_REVISION', 'APPROVED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 1
);

CREATE TABLE request_events (
    id VARCHAR(64) PRIMARY KEY,
    request_id VARCHAR(64) NOT NULL REFERENCES change_requests(id) ON DELETE CASCADE,
    actor_id VARCHAR(64) NOT NULL REFERENCES users(id),
    action VARCHAR(64) NOT NULL,
    comment VARCHAR(500) NOT NULL DEFAULT '',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE room_changes (
    id VARCHAR(64) PRIMARY KEY,
    request_id VARCHAR(64) NOT NULL UNIQUE REFERENCES change_requests(id),
    session_id VARCHAR(64) NOT NULL REFERENCES sessions(id),
    old_room_id VARCHAR(64) NOT NULL REFERENCES rooms(id),
    new_room_id VARCHAR(64) NOT NULL REFERENCES rooms(id),
    approved_by VARCHAR(64) NOT NULL REFERENCES users(id),
    applied_at TIMESTAMP WITH TIME ZONE NOT NULL,
    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE notifications (
    id VARCHAR(64) PRIMARY KEY,
    room_change_id VARCHAR(64) NOT NULL REFERENCES room_changes(id) ON DELETE CASCADE,
    user_id VARCHAR(64) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    read_at TIMESTAMP WITH TIME ZONE,
    UNIQUE (room_change_id, user_id)
);

CREATE TABLE outbox (
    id VARCHAR(64) PRIMARY KEY,
    room_change_id VARCHAR(64) NOT NULL UNIQUE REFERENCES room_changes(id) ON DELETE CASCADE,
    status VARCHAR(32) NOT NULL CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    last_error TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE map_assets (
    id VARCHAR(64) PRIMARY KEY,
    campus_id VARCHAR(64) NOT NULL REFERENCES campuses(id),
    building VARCHAR(100) NOT NULL,
    floor VARCHAR(64) NOT NULL,
    svg_or_image_url VARCHAR(500) NOT NULL,
    directions_text TEXT NOT NULL,
    UNIQUE (campus_id, building, floor)
);

CREATE TABLE audit_logs (
    id VARCHAR(64) PRIMARY KEY,
    actor_id VARCHAR(64) NOT NULL REFERENCES users(id),
    action VARCHAR(100) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    details TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_sessions_room_time ON sessions (room_id, start_time, end_time);
CREATE INDEX idx_requests_status ON change_requests (status);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at DESC);
CREATE INDEX idx_audit_logs_created ON audit_logs (created_at DESC);
