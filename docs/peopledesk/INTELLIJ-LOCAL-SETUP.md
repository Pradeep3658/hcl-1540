# PeopleDesk local IntelliJ setup (Windows)

The project now has local IntelliJ run configurations under `.idea/runConfigurations` for Eureka (8761), Auth (8083), Attendance (8081), Payroll (8082), Gateway (8080), and the React frontend (5173). `.idea` is ignored by Git, so the configurations remain on this computer and do not enter a commit.

The Spring Boot configurations use the installed `C:\Users\<you>\.jdks\ms-17.0.20.1` JDK. IntelliJ's project SDK is set to `ms-17`. This machine has that JDK installed; the system `java` command currently points to Java 8 and Maven's shell command currently uses Java 27, so use these IntelliJ configurations for application startup and select the Java 17 SDK for Maven importer/runner settings too.

## One-time local initialization

From the repository root in PowerShell, run:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Configure-PeopleDesk-IntelliJ.ps1
```

The script prompts for the existing local MySQL username and password (password input is hidden), then for an Admin email and a password you choose (also hidden). It does not rotate the MySQL password. It generates a fresh RSA-3072 signing key, Eureka password, payroll client secret and BCrypt hash, and rate-limit HMAC key using cryptographic randomness. It connects to MySQL and issues only `CREATE DATABASE IF NOT EXISTS hrms_auth_db`; it does not reset or alter the Attendance or Payroll databases. It writes secret values to a current-user-protected file at `%LOCALAPPDATA%\PeopleDesk\hrms-local\secrets.env` and persists the required environment variables in the current Windows user's environment. It prints status only, never secret values.

The protected file is a local recovery copy; IntelliJ uses the current-user environment inherited when it starts. Do not copy this file into the repository or send it in a report. If the configured Windows MySQL user cannot create the new Auth schema, ask the local database administrator to create **only** `hrms_auth_db` with `utf8mb4`, then rerun setup with an account that can connect to it. Do not run the full initialization script against existing databases.

The setup is safe to rerun: it secures an existing secrets directory, validates and reuses an existing RSA keypair and Payroll secret/hash pair, and preserves valid Eureka, rate-limit, database, and Admin values. It prompts only for missing local database or bootstrap values; malformed or mismatched cryptographic values are regenerated. A too-short Admin password is rejected with a hidden-input retry prompt.

After setup, fully exit every IntelliJ IDEA process and reopen the existing repository project. A running IDE keeps its old environment. The persisted values will be inherited again after a Windows restart. If an IntelliJ project SDK selection prompt appears, select `ms-17` at `$USER_HOME$/.jdks/ms-17.0.20.1`. Set **Settings → Build, Execution, Deployment → Build Tools → Maven → Runner → JRE** to the Project JDK (`ms-17`) as well.

## Variables supplied

| Service | Variables supplied by setup or Run Configuration |
|---|---|
| Eureka | `EUREKA_USERNAME`, `EUREKA_PASSWORD`, `EUREKA_DEFAULT_ZONE`, `EUREKA_HOSTNAME`, `PORT=8761` |
| Auth | `AUTH_DB_URL`, `AUTH_DB_USERNAME`, `AUTH_DB_PASSWORD`, `JWT_ISSUER_URI`, `JWT_KEY_ID`, `JWT_PRIVATE_KEY_PEM`, `JWT_PUBLIC_KEY_PEM`, `OIDC_CLIENT_ID`, `OIDC_REDIRECT_URI`, `OIDC_POST_LOGOUT_REDIRECT_URI`, `AUTH_RATE_LIMIT_HMAC_KEY`, `AUTH_CORS_ALLOWED_ORIGINS`, `PAYROLL_SERVICE_CLIENT_ID`, `PAYROLL_SERVICE_CLIENT_SECRET_HASH`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD_HASH`, `SESSION_COOKIE_SECURE`, `PORT=8083` |
| Attendance | `DB_URL=jdbc:mysql://localhost:3306/hrms_attendance_db`, `DB_USERNAME`, `DB_PASSWORD`, `EUREKA_DEFAULT_ZONE`, `JWT_ISSUER_URI`, `JWT_ALLOWED_AUDIENCES`, `JPA_DDL_AUTO=validate`, `JPA_SHOW_SQL=false`, `PORT=8081` |
| Payroll | `DB_URL=jdbc:mysql://localhost:3306/hrms_payroll_db`, `DB_USERNAME`, `DB_PASSWORD`, `EUREKA_DEFAULT_ZONE`, `JWT_ISSUER_URI`, `JWT_ALLOWED_AUDIENCES`, `PAYROLL_SERVICE_CLIENT_ID`, `PAYROLL_SERVICE_CLIENT_SECRET`, `AUTH_TOKEN_URI`, `JPA_DDL_AUTO=validate`, `JPA_SHOW_SQL=false`, `PORT=8082` |
| Gateway | `EUREKA_DEFAULT_ZONE`, `JWT_ISSUER_URI`, `JWT_JWKS_URI`, `JWT_EXPECTED_AUDIENCES`, `CORS_ALLOWED_ORIGINS`, `PORT=8080` |
| React | `VITE_API_URL=http://localhost:8080`, `VITE_AUTH_URL=http://localhost:8083`, Vite port 5173 |

`JWT_ALLOWED_AUDIENCES` is intentionally different for Attendance and Payroll: Attendance accepts the user API audience and the Payroll service audience; Payroll accepts the user API audience. The Gateway checks `JWT_EXPECTED_AUDIENCES=hrms-api`. CORS only permits `http://localhost:5173` locally. No credential or private signing key is in an application properties file or IntelliJ run configuration.

## Startup and restart checks

MySQL80 is installed as an Automatic Windows service on this computer and was running during setup inspection. Keep existing Attendance and Payroll databases intact. Select and start the following IntelliJ configurations one at a time, waiting for the prior service to report `Started` and become healthy before continuing:

1. `PeopleDesk Eureka (8761)`
2. `PeopleDesk Auth Service (8083)`
3. `PeopleDesk Attendance Service (8081)`
4. `PeopleDesk Payroll Service (8082)`
5. `PeopleDesk API Gateway (8080)`
6. `PeopleDesk Frontend (5173)`

Open `http://localhost:5173`. Auth performs the first migration and creates the Admin account only if that email is not already present. On restart, existing account rows and business records are preserved. For a stop/restart check, stop each IntelliJ process with its red Stop button, then start it again in the same order. Stop in reverse order when shutting down. Leave MySQL running. No Compound configuration is provided because IntelliJ does not wait for a service's application-level health/readiness before starting the next member; starting services sequentially avoids hiding dependency failures.

Check health in a browser or with `Invoke-WebRequest` after each service reports Started: `http://localhost:8761/actuator/health`, `http://localhost:8083/actuator/health`, `http://localhost:8081/actuator/health`, `http://localhost:8082/actuator/health`, and `http://localhost:8080/actuator/health`. Eureka may prompt for its local HTTP Basic credentials; use the local user environment without copying them into a command line or report. The React page should load, and its sign-in redirects to Auth. For full OAuth, ownership, attendance, and payroll checks, use the disposable-account instructions in [SECURITY.md](SECURITY.md); do not perform write tests against existing business records.

## Troubleshooting

- If IDEA still reports `Could not resolve placeholder 'EUREKA_PASSWORD'`, the IDE process was not fully restarted after the one-time setup, or the setup script did not complete. Run setup again in PowerShell and verify that `EUREKA_PASSWORD` is present in the Windows user's environment **without printing its value**.
- If MySQL authentication fails, rerun setup and supply the existing MySQL account/password. The script never changes it.
- If a service fails Hibernate validation, the existing schema does not match the entities. `validate` is deliberate to prevent automatic changes to existing tables; investigate against a database copy rather than switching to `update` on the existing records.
- If a port is occupied, stop only the known process using that port or choose a different local port and update the matching callback/issuer settings together. Do not change the OAuth issuer independently from the signing service URL.
- To remove this local setup later, first close IntelliJ, remove only the PeopleDesk variables from the current-user environment, delete `%LOCALAPPDATA%\PeopleDesk\hrms-local\secrets.env` and its directory, and remove the local `.idea/runConfigurations` files. This does not delete or modify any database.
