# PeopleDesk HRMS

PeopleDesk is a human resources management application with employee, attendance, and payroll workflows. The repository contains a React/Vite frontend and five Java 17/Spring Boot services.

## Features

- Create, list, update, and delete employees.
- Prevent deletion of an employee while attendance history exists, preserving referential integrity.
- Record, list, filter, update, and delete attendance. Each employee can have one record per date; statuses are `PRESENT`, `ABSENT`, and `LEAVE`.
- Create and view payroll records, filter by month/year or employee, and delete records.
- Calculate net salary as basic salary plus bonus minus deductions.
- Optionally calculate attendance-based deductions through a separate payroll endpoint. That flow requires 26 unique attendance records for the month and deducts basic salary proportionally for absent days.
- Discover services through Eureka and route UI requests through the API Gateway.
- Sign in with OpenID Connect Authorization Code + PKCE. Admin provisions accounts; ADMIN/HR manage HR records; EMPLOYEE accounts can read only their linked profile, attendance, and payroll.

No public registration or employee self-service clock-in/out is provided. Attendance is not automatically imported into payroll; attendance-based calculation is an explicit payroll request. Hibernate validates the business schemas on startup. Auth accounts are stored in a separate `hrms_auth_db` schema managed by Flyway; existing employee, attendance, and payroll records are not migrated or changed.

## Technology

Java 17, Spring Boot, Spring Cloud, Spring Authorization Server, Spring Security, OAuth 2.0, OpenID Connect, JWT/JWKS, BCrypt, Netflix Eureka, Spring Cloud Gateway MVC, OpenFeign, Spring Data JPA, Flyway, Hibernate, MySQL 8, Maven, React 19, Vite, `oidc-client-ts`, JavaScript, and CSS.

## Architecture

```mermaid
flowchart LR
  Browser[React frontend :5173] -->|OIDC Authorization Code + PKCE| Auth[Auth service :8083]
  Browser -->|Bearer access token| Gateway[API Gateway :8080]
  Auth --> AuthDB[(hrms_auth_db)]
  Gateway -->|lb://hrmsattendanceservice| Attendance[Attendance service :8081]
  Gateway -->|lb://hrmspayroll| Payroll[Payroll service :8082]
  Payroll -->|OpenFeign via Eureka| Attendance
  Attendance --> AttendanceDB[(hrms_attendance_db)]
  Payroll --> PayrollDB[(hrms_payroll_db)]
  Eureka[Eureka server :8761] --- Gateway
  Eureka --- Attendance
  Eureka --- Payroll
  Eureka --- Auth
  MySQL[(MySQL :3306)] --- AttendanceDB
  MySQL --- PayrollDB
```

The browser calls the gateway. Eureka-backed load balancing resolves the attendance and payroll service names. Payroll uses `AttendanceClient` (OpenFeign) to read monthly attendance. Each service persists to its own database schema in MySQL.

## Folder layout

```text
hrmseurekaserver/                 Eureka registry
hrmsauthservice/                  OIDC authorization server and account API
hrmsattendanceservice/            Employee and attendance APIs
hrmspayroll/                      Payroll APIs and Feign client
hrmsapigateway/                   Gateway routes and CORS
hrmsFrontend/hrmsFrontend/        React/Vite application
docker-compose.hrms.yml           Local HRMS stack
deployment/mysql/init.sql         Creates the second local schema
docs/peopledesk/                  HRMS and deployment guides
```

## Local ports and service URLs

| Component | Port | Local URL |
| --- | ---: | --- |
| Eureka | 8761 | http://localhost:8761 |
| Auth Service | 8083 | http://localhost:8083 |
| Gateway | 8080 | http://localhost:8080 |
| Attendance | 8081 | http://localhost:8081 |
| Payroll | 8082 | http://localhost:8082 |
| Vite frontend | 5173 | http://localhost:5173 |
| MySQL | 3306 | localhost:3306 |

Direct access to Eureka, attendance, and payroll requires authentication. Actuator exposes only `/actuator/health`; details are hidden. Swagger may be available directly on services but requires a valid bearer token. The gateway intentionally exposes the application APIs, not Swagger routes.

## REST API

Gateway paths below include the service prefix. The gateway strips that prefix before forwarding.

### Employees (`/attendance`)

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/attendance/employees` | List employees |
| POST | `/attendance/addEmp` | Create employee (name, email, designation, and techStack required) |
| GET | `/attendance/findbyid/{id}` | Find employee |
| PUT | `/attendance/updateEmp/{id}` | Update employee |
| DELETE | `/attendance/deleteEmp/{id}` | Delete employee |

### Attendance (`/attendance/attendance`)

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/attendance/attendance` | Create record |
| GET | `/attendance/attendance` | List records |
| GET | `/attendance/attendance/{id}` | Find record |
| GET | `/attendance/attendance/employee/{employeeId}` | List employee records |
| GET | `/attendance/attendance/date/{yyyy-MM-dd}` | List records for a date |
| PUT | `/attendance/attendance/{id}` | Update record |
| DELETE | `/attendance/attendance/{id}` | Delete record |

Attendance request fields: `employeeId`, `attendanceDate` (`yyyy-MM-dd`), `status`, `checkInTime` and `checkOutTime` (`HH:mm:ss`, optional). Check-in/out times are accepted only for `PRESENT`; a checkout requires a check-in.

### Payroll (`/payroll/api/payroll`)

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/payroll/api/payroll` | Create payroll record |
| POST | `/payroll/api/payroll/attendance-based` | Create payroll using attendance deductions |
| GET | `/payroll/api/payroll` | List payroll records |
| GET | `/payroll/api/payroll/{id}` | Find payroll record |
| GET | `/payroll/api/payroll/employee/{employeeId}` | List employee payroll |
| GET | `/payroll/api/payroll/monthly?month={month}&year={year}` | Filter by month/year |
| GET | `/payroll/api/payroll/attendance-health` | Check attendance service via Feign |
| DELETE | `/payroll/api/payroll/{id}` | Delete payroll record |

Employee salary is displayed as a monthly salary; existing stored values and API fields are unchanged. Payroll input fields are `employeeId`, `basicSalary`, `bonus`, `deductions`, `month`, and `year`. `basicSalary` is the monthly basic amount for the selected payroll month, and net salary is calculated server-side. Dashboard attendance rate is present employees divided by the distinct employee count; ABSENT and LEAVE count as marked, and duplicate or invalid-status records are ignored.

Every API request requires a JWT. Tokens are RS256 signed, limited to eight minutes, checked for issuer, audience, and expiry, and are never persisted by the frontend. Payroll uses a separate five-minute client-credentials token scoped to attendance reads. See [SECURITY.md](SECURITY.md) for role rules, environment setup, and limitations.

## Configure and run locally

### Option A: Docker Compose

Install Docker Desktop with Compose. Copy `.env.hrms.example` to `.env.hrms`, replace every placeholder with newly generated local-only values, then run:

```powershell
docker compose --env-file .env.hrms -f docker-compose.hrms.yml up --build
```

Open http://localhost:5173. Stop the stack with `docker compose --env-file .env.hrms -f docker-compose.hrms.yml down`. Persistent MySQL data is stored in the `hrms_mysql_data` volume. Use `down -v` only when you deliberately want to delete that local database volume.

### Option B: Run services separately

Create both schemas and the application tables with the included setup script (for example, after starting local MySQL):

```text
# In the MySQL interactive client, from the repository root:
mysql> SOURCE deployment/mysql/init.sql;
```

Set `DB_USERNAME` and `DB_PASSWORD` in the shell. The services default to `root` for the username and require `DB_PASSWORD`. Start components in this order, each in a separate terminal:

```powershell
# In separate terminals, from the repository root, first load `.env.hrms` process variables in each terminal, then start:
Set-Location hrmseurekaserver; mvn spring-boot:run
Set-Location hrmsauthservice; mvn spring-boot:run
Set-Location hrmsattendanceservice; mvn spring-boot:run
Set-Location hrmspayroll; mvn spring-boot:run
Set-Location hrmsapigateway; mvn spring-boot:run
Set-Location hrmsFrontend/hrmsFrontend; npm ci; npm run dev
```

Run the five backend apps in separate terminals (Auth, Eureka, Attendance, Payroll, Gateway) with variables from `.env.hrms` available in each terminal. Set `SESSION_COOKIE_SECURE=false` for local HTTP only. In host-run mode use `JWT_JWKS_URI=http://localhost:8083/oauth2/jwks`, `AUTH_TOKEN_URI=http://localhost:8083/oauth2/token`, and an authenticated Eureka URL. Compose sets internal service URLs. Set exact CORS origins, never wildcards. `JPA_DDL_AUTO=validate`; business tables must already exist. The auth migration creates tables only in the new auth schema.

## Validation

From each backend module, run `mvn test` and `mvn package`. From `hrmsFrontend/hrmsFrontend`, run:

```powershell
npm ci
npm run lint
npm test
npm run build
```

For environment generation, account bootstrap, exact manual startup, Railway and Vercel variables, and manual security checks, see [SECURITY.md](SECURITY.md) and [DEPLOYMENT.md](DEPLOYMENT.md). No cloud resources are created by this repository configuration.

## Troubleshooting

- **Service cannot connect to MySQL:** verify MySQL is running, both schemas exist, and `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` match the deployment's database provider.
- **Service does not appear in Eureka:** check `EUREKA_DEFAULT_ZONE`, the Eureka service port, and service logs. In Compose, use `http://eureka:8761/eureka/`; `localhost` refers to the container itself.
- **Gateway returns 503:** wait for Eureka registration, then check that the target service is healthy and registered under `hrmsattendanceservice` or `hrmspayroll`.
- **Browser reports CORS errors:** set the gateway's `CORS_ALLOWED_ORIGINS` to the exact scheme and host of the frontend; do not use `*` in a production setting.
- **Vercel UI refresh returns 404:** confirm the Vercel project uses `hrmsFrontend/hrmsFrontend` as its root and includes the SPA rewrite in `vercel.json`.
- **Payroll attendance calculation rejects input:** it requires 26 unique daily records for the selected employee/month.

## Future work

Add externalized OAuth authorization persistence for horizontal scaling, key rotation overlap, database-backed end-to-end tests, production observability, and an audited payroll approval workflow.
