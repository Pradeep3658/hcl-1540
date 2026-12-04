# Repository projects

This repository contains several Java training projects, certificates, a JWT demo, and the PeopleDesk HRMS microservices project. Existing projects are retained in their original folders.

## PeopleDesk HRMS

PeopleDesk is a Java 17/Spring Boot and React application for employee, attendance, and payroll management. It uses Eureka for service discovery, Spring Cloud Gateway for routing, OpenFeign for payroll-to-attendance calls, and MySQL for persistence.

- [PeopleDesk project guide](docs/peopledesk/README.md)
- [Local Docker and production deployment guide](docs/peopledesk/DEPLOYMENT.md)

## Other repository content

- `backend/` and `frontend/`: JWT demo application
- `hclhrms/`, `hrms/`, `SpringCoreFundamental/`, and `src/`: existing training projects
- `CERTIFICATES/`: course certificates

The PeopleDesk services are in `hrmseurekaserver/`, `hrmsattendanceservice/`, `hrmspayroll/`, and `hrmsapigateway/`; its React application is in `hrmsFrontend/hrmsFrontend/`.
