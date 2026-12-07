ALTER TABLE app_user
    ADD COLUMN workspace_id VARCHAR(36) NOT NULL DEFAULT 'legacy',
    ADD COLUMN full_name VARCHAR(120) NULL,
    ADD INDEX idx_app_user_workspace (workspace_id),
    ADD UNIQUE INDEX uk_app_user_workspace_employee (workspace_id, employee_id),
    DROP INDEX employee_id;

CREATE TABLE signup_capacity (
    id INT PRIMARY KEY,
    registrations INT NOT NULL DEFAULT 0,
    window_start BIGINT NOT NULL DEFAULT 0,
    attempts INT NOT NULL DEFAULT 0
);
INSERT INTO signup_capacity (id) VALUES (1);

CREATE TABLE signup_ip_limit (
    bucket_key CHAR(64) PRIMARY KEY,
    window_start BIGINT NOT NULL,
    attempts INT NOT NULL,
    INDEX idx_signup_ip_window (window_start)
);
