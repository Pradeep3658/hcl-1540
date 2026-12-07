ALTER TABLE hrms_attendance_db.attendance
    ADD COLUMN workspace_id VARCHAR(36) NOT NULL DEFAULT 'legacy',
    ADD INDEX idx_attendance_workspace (workspace_id);
