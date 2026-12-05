CREATE DATABASE IF NOT EXISTS hrms_attendance_db;
CREATE DATABASE IF NOT EXISTS hrms_payroll_db;
CREATE DATABASE IF NOT EXISTS hrms_auth_db;

USE hrms_attendance_db;

CREATE TABLE IF NOT EXISTS employees (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255),
    email VARCHAR(255),
    department VARCHAR(255),
    designation VARCHAR(255),
    tech_stack VARCHAR(255),
    salary DOUBLE,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS attendance (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    attendance_date DATE NOT NULL,
    status VARCHAR(255) NOT NULL,
    check_in_time TIME(6),
    check_out_time TIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_attendance_employee_date UNIQUE (employee_id, attendance_date),
    CONSTRAINT fk_attendance_employee FOREIGN KEY (employee_id) REFERENCES employees (id)
);

USE hrms_payroll_db;

CREATE TABLE IF NOT EXISTS payroll (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT,
    basic_salary DECIMAL(38, 2),
    bonus DECIMAL(38, 2),
    deductions DECIMAL(38, 2),
    net_salary DECIMAL(38, 2),
    month INT,
    year INT,
    PRIMARY KEY (id)
);
