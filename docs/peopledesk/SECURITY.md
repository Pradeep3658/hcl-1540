# PeopleDesk authentication and security guide

## Design

`hrmsauthservice` is the OAuth 2.0 Authorization Server and OIDC Provider on port 8083. The React public client uses Authorization Code + PKCE; it has no client secret. The browser receives an RS256 JWT access token valid for eight minutes. The frontend keeps its `User` and access token in an in-memory OIDC store. `sessionStorage` holds only the short-lived OIDC state/PKCE transaction needed across the browser redirect, never access or ID tokens. A reload therefore requires a new sign-in.

Auth publishes its active RSA public key at `/.well-known/openid-configuration`'s JWKS URL (`/oauth2/jwks`). API services pin the RS256 algorithm and validate signature, issuer, expiry/not-before, and an accepted audience. Gateway accepts `hrms-api`; Attendance accepts `hrms-api` and the narrow service audience `hrms-attendance-api`; Payroll accepts `hrms-api`. The Auth account API uses `hrms-api`.

| Role | Allowed operations |
| --- | --- |
| ADMIN | Account provisioning and all employee, attendance, and payroll operations |
| HR | Employee, attendance, and payroll read/write operations; cannot manage accounts |
| EMPLOYEE | Read only their linked employee profile, attendance, and payroll; no clock-in/out |

Admin provisions `/api/admin/accounts` in Auth. Employee accounts require a unique `employeeId` link. Account passwords are BCrypt strength 12, from 14 to 72 UTF-8 bytes, and are never returned by the account API. Public registration is disabled. Five failed login attempts for the same HMAC-obfuscated account key trigger a 15-minute block. Payroll gets a separate five-minute client-credentials JWT with only `attendance.read`; its raw client secret is configured only on Payroll and the matching BCrypt hash only on Auth.

Gateway, Attendance, and Payroll all validate JWTs independently. Thus direct service ports are protected as well as gateway routes. Method authorization assigns management actions to ADMIN/HR, and ownership checks compare the signed `employee_id` claim with the requested employee or the employee relation on an attendance/payroll row. Eureka requires HTTP Basic authentication for its UI and registry endpoints; only health is public. Actuator exposes only health and hides health details. CORS uses exact origins, and browser API calls use bearer tokens rather than cross-origin session cookies.

## Database impact

Auth uses the separate `hrms_auth_db`. On a fresh Compose volume, `deployment/mysql/init.sql` creates this schema alongside the pre-existing schemas. Flyway creates only `app_user`, `app_user_role`, and `login_rate_limit` in `hrms_auth_db`. Existing employee, attendance, and payroll tables and records are untouched. If a MySQL volume already exists, its init scripts do not run again: create only the new schema with `CREATE DATABASE IF NOT EXISTS hrms_auth_db;` using a database administrator before starting Auth. Do not run `down -v` against a volume containing records you need.

## Secret generation and local account setup

1. Copy `.env.hrms.example` to the ignored `.env.hrms`. Replace every placeholder with a unique local value. Use a separate production value for every service and store production secrets in the hosting provider's secret manager.
2. Generate an RSA keypair of at least 3072 bits using OpenSSL:

   ```powershell
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out jwt-private.pem
   openssl pkey -in jwt-private.pem -pubout -out jwt-public.pem
   ```

   Put each PEM into the corresponding `.env.hrms` setting with line breaks encoded as literal `\n` sequences. The private key must never be committed or pasted into an issue/report. Keep a protected backup for planned key rotation. Delete the temporary key files securely when finished.
3. Generate independent random material, without printing it into project files:

   ```powershell
   openssl rand -hex 32
   openssl rand -hex 32
   ```

   Use one result for `AUTH_RATE_LIMIT_HMAC_KEY` and the other for `PAYROLL_SERVICE_CLIENT_SECRET`. Use strong URI-safe alphanumeric values for Eureka credentials because clients put them in the registry URL.
4. Build the Auth service and use its interactive, non-echoing BCrypt helper once for the Payroll client secret and once for the optional first Admin password. It prints only a BCrypt hash; store that result in `PAYROLL_SERVICE_CLIENT_SECRET_HASH` or `BOOTSTRAP_ADMIN_PASSWORD_HASH`, respectively. Do not add hashes or raw input to Git or reports.

   ```powershell
   mvn -f hrmsauthservice/pom.xml -DskipTests package
   mvn -f hrmsauthservice/pom.xml spring-boot:run -Dspring-boot.run.main-class=com.peopledesk.auth.security.BcryptHashCli
   ```

   Use the prompted secret for the raw Payroll secret in `.env.hrms` and its hash in Auth configuration. For the Admin password, set both `BOOTSTRAP_ADMIN_EMAIL` and the generated hash. The bootstrap creates the account only if that email is absent; it never resets an existing account. Leave both blank if an administrator will be provisioned through a separately controlled initial setup. Do not use the helper with command-line password arguments.
5. For local HTTP only, keep `SESSION_COOKIE_SECURE=false`; use `true` behind HTTPS. Set `JWT_ISSUER_URI=http://localhost:8083`, `OIDC_REDIRECT_URI=http://localhost:5173/login/callback`, `OIDC_POST_LOGOUT_REDIRECT_URI=http://localhost:5173/login`, and the matching frontend URLs. Set issuer to an HTTPS URL in any deployed environment.

## Local startup

### Compose (recommended)

From the repository root in PowerShell:

```powershell
Copy-Item .env.hrms.example .env.hrms
# Edit .env.hrms locally and generate every value as described above.
docker compose --env-file .env.hrms -f docker-compose.hrms.yml config --quiet
docker compose --env-file .env.hrms -f docker-compose.hrms.yml up --build
```

This starts MySQL, secured Eureka, Auth, Attendance, Payroll, Gateway, and the PeopleDesk frontend. Open `http://localhost:5173`. Stop without deleting the database with `docker compose --env-file .env.hrms -f docker-compose.hrms.yml down`.

### Run each backend in its own terminal

Start local MySQL first and apply `deployment/mysql/init.sql` only to a disposable local database, or create just the new `hrms_auth_db` schema if using a database with existing records. In each new PowerShell terminal, load `.env.hrms` into that terminal's process environment without echoing values:

```powershell
Get-Content .env.hrms | ForEach-Object {
  if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
  $name, $value = $_ -split '=', 2
  [Environment]::SetEnvironmentVariable($name.Trim(), $value, 'Process')
}
```

Run each command from the repository root in a separate terminal. Before Attendance and Payroll, set their distinct `DB_URL` values; before Auth, set `AUTH_DB_URL`, `AUTH_DB_USERNAME=$env:DB_USERNAME`, and `AUTH_DB_PASSWORD=$env:DB_PASSWORD`. Set the proper service port. After importing the environment, build the authenticated local Eureka URL without echoing secrets: `$env:EUREKA_DEFAULT_ZONE="http://$($env:EUREKA_USERNAME):$($env:EUREKA_PASSWORD)@localhost:8761/eureka/"`. Keep the issuer/JWKS URL consistent with `.env.hrms` and use Auth's JWKS endpoint reachable from the host.

```powershell
$env:SERVER_PORT='8761'; Set-Location hrmseurekaserver; mvn spring-boot:run
$env:SERVER_PORT='8083'; $env:AUTH_DB_URL='jdbc:mysql://localhost:3306/hrms_auth_db'; Set-Location hrmsauthservice; mvn spring-boot:run
$env:SERVER_PORT='8081'; $env:DB_URL='jdbc:mysql://localhost:3306/hrms_attendance_db'; Set-Location hrmsattendanceservice; mvn spring-boot:run
$env:SERVER_PORT='8082'; $env:DB_URL='jdbc:mysql://localhost:3306/hrms_payroll_db'; Set-Location hrmspayroll; mvn spring-boot:run
$env:SERVER_PORT='8080'; Set-Location hrmsapigateway; mvn spring-boot:run
Set-Location hrmsFrontend/hrmsFrontend; npm ci; npm run dev
```

The five backend processes use ports Eureka 8761, Auth 8083, Attendance 8081, Payroll 8082, and Gateway 8080; Vite uses 5173. The Auth server must start before the browser sign-in; Eureka must start before the registry clients. Ensure Eureka's `EUREKA_DEFAULT_ZONE` has the matching Basic credentials. The Vite proxy routes APIs through Gateway only.

## Manual security checks

Use a fresh, disposable local database with synthetic test accounts and records. Do not test write operations against existing employee/payroll data.

1. Open the frontend, choose **Continue to sign in**, and verify the browser redirects to Auth. Sign in with the provisioned synthetic Admin. Confirm callback returns to `/dashboard`, and verify `localStorage` and `sessionStorage` contain no access/ID token (session storage may contain temporary PKCE state during the redirect only).
2. Sign out. Verify Auth ends the OIDC session and returns to `/login`; the previous in-memory API session is no longer usable. Reloading a signed-in page should require a new login because tokens are memory-only.
3. Call an application endpoint without `Authorization`: expect `401`. Repeat with malformed, tampered, wrong-issuer, wrong-audience, or expired JWT: expect `401`. A valid user token should pass the gateway and resource server checks.
4. Sign in as an EMPLOYEE. Read `/attendance/employees/me`, `/attendance/attendance/employee/{ownEmployeeId}`, and `/payroll/api/payroll/employee/{ownEmployeeId}` successfully. Request a different employee's profile, attendance, or payroll and expect `403`. Attempt list/write routes and verify `403`; the UI must omit account/record management actions.
5. Sign in as HR. Verify employee, attendance, and payroll operations work, while `/api/admin/accounts` returns `403`. Sign in as ADMIN and verify the account API and all HRMS actions are available. Verify the `/register` route redirects to login and never sends a request to the old registration URL.
6. Call Attendance directly on port 8081 and Payroll directly on 8082 without a bearer token: expect `401`; repeat with a token to verify the same authorization rules apply. Do not expose either service publicly in a deployed environment.
7. As HR/Admin, call `/payroll/api/payroll/attendance-health` to exercise Payroll's client-credentials token and Feign call. Verify an `attendance.read` token is accepted only for the Attendance read path and cannot authorize Payroll actions.
8. Try a disallowed browser Origin against Gateway/Auth; the response must omit permissive CORS headers. Check direct Eureka registry/UI access without Basic credentials returns `401`, while health is readable without registry credentials.
9. In the disposable Auth database, submit five invalid sign-ins for one synthetic user and verify the next attempt is rate-limited with `429`. Do not perform this against a shared account or production environment.

## Security limitations to resolve before a real production rollout

- Authorization codes, consent data, and browser login sessions currently use in-memory Auth Service storage. Run one Auth replica only; restarting it invalidates pending codes/sessions. Horizontal scaling or durable authorization requires persistent authorization/consent storage and shared session management.
- Access JWTs are self-contained and remain usable until their eight-minute expiry if an account is disabled or its role changes. There is no token revocation list or refresh-token rotation.
- JWT key rotation currently supports one active signing key. Plan overlapping JWKS key publication and verification before rotating a production key; a simple key replacement immediately invalidates all currently issued tokens.
- Login rate limiting is by a privacy-preserving email HMAC and requires the Auth MySQL store. It does not implement IP/device limits or distributed edge throttling.
- The configured Eureka Basic credentials travel over HTTP between private services. Keep the registry and clients on a trusted private network, use strong URI-safe secrets, and use TLS wherever the platform supports it. Never create a public Eureka domain.
- The initial bootstrap Admin is an operator-controlled environment step. Keep the bcrypt hash private, remove bootstrap variables after initial account creation, and verify the Admin account with a separate controlled process.
- Legacy certificate PDFs are still tracked elsewhere in this repository by explicit instruction. `.gitignore` prevents new `CERTIFICATES/**/*.pdf` paths from being added but does not untrack existing files or remove historical content. Do not make a repository public until the owner has resolved the certificate/privacy and history findings from the pre-push audit.
- Rotate any credential identified as exposed by the prior history audit manually, after coordinating services that use it. No existing password, key, employee record, or Git history is changed by this work.
