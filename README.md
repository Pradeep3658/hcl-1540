# Repository projects

This repository contains several Java training projects, certificates, a JWT demo, and the PeopleDesk HRMS microservices project. Existing projects are retained in their original folders.

## PeopleDesk HRMS

**Live site** [PeopleDesk on AWS EC2](https://people.18-234-111-59.sslip.io/)

PeopleDesk supports employee records, attendance tracking, regular and attendance-based payroll, and role-based access for Admin, HR, and Employee users. Admins manage accounts, HR manages employee records and payroll, and Employees can view their own records.

Public signup creates an isolated demo workspace with a sample employee and a workspace administrator. Use fictional employee data when trying the demo. Existing accounts and records stay in the original workspace. The live signup form becomes available once the production rollout is enabled.

### Architecture and stack

A single EC2 instance runs the stack in Docker Compose. Caddy terminates HTTPS and serves the React and Vite frontend. Spring Cloud Gateway routes requests to Attendance and Payroll, Eureka provides service discovery, and Payroll reads attendance through OpenFeign. The Auth service uses Spring Security and OpenID Connect with PKCE and JWTs. The backend uses Java 17, Spring Boot, and Maven. MySQL 8.4 stores records in a persistent Docker volume.

### Deployment

The [deployment guide](docs/peopledesk/DEPLOYMENT.md#ec2-cicd) covers the three Compose layers, the restricted SSH account, and the GitHub production environment. The [CI/CD workflow](.github/workflows/deploy.yml) builds and tests all five Java modules and React. A reviewed merge to `main` can deploy after CI passes and a production reviewer approves. Deployment uses the existing Compose project and MySQL volume. Secrets stay in the GitHub production environment and the VM's owner-readable configuration.

### Verified results

- Public HTTPS, frontend callback, OIDC sign-in for all three roles, secure session cookies, and the logout redirect passed.
- Production API tests passed for employee create, read, update and delete, attendance create, read, update and delete, and both payroll calculations. Employee access to other records and management routes was denied. Temporary test records were removed.
- MySQL stayed healthy and retained the synthetic admin record across a container restart. All eight containers were running during verification, and only Caddy published application ports.
- All five Maven builds passed with 20 backend tests. The React build and seven frontend tests passed.

- [PeopleDesk project guide](docs/peopledesk/README.md)
- [Local Docker and production deployment guide](docs/peopledesk/DEPLOYMENT.md)

## Other repository content

- `backend/` and `frontend/`: JWT demo application
- `hclhrms/`, `hrms/`, `SpringCoreFundamental/`, and `src/`: existing training projects
- `CERTIFICATES/`: course certificates

The PeopleDesk services are in `hrmseurekaserver/`, `hrmsauthservice/`, `hrmsattendanceservice/`, `hrmspayroll/`, and `hrmsapigateway/`. The React application is in `hrmsFrontend/hrmsFrontend/`.
