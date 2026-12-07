ALTER TABLE hrms_attendance_db.employees
    ADD COLUMN workspace_id VARCHAR(36) NOT NULL DEFAULT 'legacy',
    ADD INDEX idx_employees_workspace (workspace_id);
