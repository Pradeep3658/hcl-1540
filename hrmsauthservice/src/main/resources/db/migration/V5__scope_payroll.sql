ALTER TABLE hrms_payroll_db.payroll
    ADD COLUMN workspace_id VARCHAR(36) NOT NULL DEFAULT 'legacy',
    ADD INDEX idx_payroll_workspace (workspace_id);
