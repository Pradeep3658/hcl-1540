# PeopleDesk deployment guide

The verified EC2 deployment serves the frontend and backend through Caddy on one VM. The Railway and Vercel sections below describe the earlier split-hosting setup. Keep environment files and private keys outside Git.

## EC2 CI/CD

PeopleDesk is available at [the public EC2 frontend](https://people.18-234-111-59.sslip.io/). The workflow in `.github/workflows/deploy.yml` tests and builds all five Java modules and React on pull requests and pushes to `main`. Only a successful push to `main` can request a deployment. Deployments run one at a time.

The current VM has the root-owned script, scoped deployment account, read-only GitHub mirror, and restricted CI public key. The matching key is stored as a GitHub production secret. GitHub requires a pull request and passing CI on `main`, and the `production` environment requires deployment approval. An administrator can retrieve the synthetic account password directly on the VM from `/home/ubuntu/.peopledesk-demo-admin-password`. The account email is `demo-admin@example.com`.

## Public signup rollout

The integration job starts a disposable Compose project and checks signup, OIDC sign-in, legacy accounts, role permissions, two isolated demo workspaces, and persistence after restarting MySQL and Auth. Production approval still applies.

1. On the VM, take an owner-readable logical backup of the three HRMS schemas using the MySQL administrator. Keep the current Compose project and record the deployed commit before applying the migrations. The backup contains account hashes and application data and stays on the VM.
2. Keep `SIGNUP_ENABLED=false` in the production environment for the first rollout. Auth Flyway V2–V5 adds workspace columns and indexes. Existing records default to the legacy workspace. If Auth uses a non-root MySQL login, the database administrator must temporarily grant that account `ALTER`, `CREATE`, and `INDEX` on `hrms_attendance_db.employees`, `hrms_attendance_db.attendance`, and `hrms_payroll_db.payroll`. Auth also needs its existing application privileges on the three schemas. Revoke the temporary DDL grants after the migrations succeed.
3. Approve the GitHub deployment. Verify the deployed revision, all services, and a legacy sign-in before setting `SIGNUP_ENABLED=true` in the VM's `.env.hrms`. Recreate the Auth container with the same project and Compose layers, then verify two demo sign-ins and their isolation over public HTTPS.
4. Disable signup and recreate Auth if registration has to be suspended. Before any demo rows are created, the previous application revision can run against the additive schema. Once demo rows exist, retain the workspace-aware application on rollback. An older unscoped revision could expose demo records to legacy accounts. If restoring the previous database snapshot is necessary, coordinate a maintenance window and preserve post-backup changes before restoring.

Registration accepts passphrases of at least 14 characters within BCrypt's 72-byte limit. It uses an eight-attempt IP limit and a 40-attempt deployment limit per 15-minute window, plus a maximum of 100 registered demo workspaces. Each workspace starts with a fictional employee and has limits on demo accounts, employees, attendance records, and payroll records.

1. Require a pull request and the configured CI jobs for changes to `main`. Configure the GitHub `production` environment to allow only `main`. Enable required deployment reviewers if available on the current plan.
2. Create a dedicated Linux account named `peopledesk-deploy` with a locked password, a login shell, and no Docker group membership. Allow only the root-owned deployment script through sudo. Run `visudo` to install and validate the rule:

   ```sudoers
   peopledesk-deploy ALL=(root) NOPASSWD: /usr/local/sbin/peopledesk-deploy ""
   ```

   Authorize a separate CI public key for that account with this single `authorized_keys` line. Use the CI public key in place of the placeholder.

   ```text
   restrict,command="printf '%s\\n' \"$SSH_ORIGINAL_COMMAND\" | sudo -n /usr/local/sbin/peopledesk-deploy" ssh-ed25519 CI_PUBLIC_KEY
   ```

3. Keep a root-owned bare repository at `/var/lib/peopledesk/source.git` with `origin` pointing to the GitHub repository. For private GitHub access, give the VM a separate read-only repository deploy key and pin GitHub's SSH host key using a trusted source. Keep the current host-only `.env.hrms` in `/home/ubuntu/hrms_aws/hcl-1540/` with mode `0600`.
4. Set the GitHub `production` environment variables `DEPLOY_HOST` to `18.234.111.59` and `DEPLOY_KNOWN_HOSTS` to the trusted EC2 OpenSSH known-hosts line for that IP. Add the CI private key as the `DEPLOY_SSH_KEY` environment secret.
5. Merge the configuration through the review process and verify the first production run. The VM accepts a deployment only for GitHub's current `main` SHA. The script builds and starts the three Compose layers under the existing `hcl-1540` project, which keeps the MySQL volume, and checks the public HTTPS endpoints.

## Railway: backend services

The repository uses Railway's current project-level `.railway/railway.ts` IaC format to describe five services. Railway has deprecated per-service `railway.json`/`railway.toml` for new services, so use `railway config plan` to review the proposed resources before applying anything. The configuration describes services but does not provision a database or set secrets. [Railway IaC guide](https://docs.railway.com/infrastructure-as-code) [Railway migration notice](https://docs.railway.com/config-as-code).

Install the pinned IaC dependencies with `npm ci --prefix .railway`, install Railway CLI, authenticate with `railway login`, link the intended project/environment with `railway link`, then run `railway config plan` from the repository root. Review its service list before `railway config apply`; applying creates or updates cloud resources. No plan or apply was run for this repository.

Use a Railway MySQL service or an external managed MySQL instance. Configure its hostname, port, username, and password as Railway variables. Railway's MySQL service exposes `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, and `MYSQLPASSWORD` variables; use Railway variable references or copy these values into the application's service variables. [Railway MySQL guide](https://docs.railway.com/databases/mysql).

The IaC file assigns `PORT=8761` for Eureka, `8083` for Auth, `8081` for attendance, `8082` for payroll, and `8080` for gateway. Do not generate a public domain for Eureka or the data services. Give Auth and Gateway HTTPS public domains for browser OIDC and API use; keep Attendance, Payroll, and Eureka private. Set `SESSION_COOKIE_SECURE=true` on Auth.

Set these variables on the attendance service:

| Variable | Value |
| --- | --- |
| `DB_URL` | `jdbc:mysql://${{ <mysql-service>.MYSQLHOST }}:${{ <mysql-service>.MYSQLPORT }}/hrms_attendance_db` |
| `DB_USERNAME` | `${{ <mysql-service>.MYSQLUSER }}` |
| `DB_PASSWORD` | `${{ <mysql-service>.MYSQLPASSWORD }}` as a Railway variable reference |
| `EUREKA_DEFAULT_ZONE` | `http://<EUREKA_USERNAME>:<EUREKA_PASSWORD>@<Eureka private domain>:8761/eureka/` |
| `JWT_ISSUER_URI` | Public Auth HTTPS URL, exactly the issuer in discovery/JWTs |
| `JWT_JWKS_URI` | Auth JWKS URL (reachable by the service) |
| `JWT_EXPECTED_AUDIENCES` | `hrms-api,hrms-attendance-api` |
| `JPA_SHOW_SQL` | `false` |

Set the same database and Eureka variables on payroll, with `hrms_payroll_db` as schema. Also set `JWT_ISSUER_URI`, `JWT_JWKS_URI`, `JWT_EXPECTED_AUDIENCES=hrms-api`, `AUTH_TOKEN_URI`, `PAYROLL_SERVICE_CLIENT_ID`, and `PAYROLL_SERVICE_CLIENT_SECRET` on Payroll. Give Payroll and Attendance only the database privileges they need. Set `EUREKA_USERNAME`/`EUREKA_PASSWORD` on Eureka and include those credentials in each client's private `EUREKA_DEFAULT_ZONE` URL; use URI-safe alphanumeric passwords or URL-encode them.

Create the separate `hrms_auth_db` schema before the first Auth startup. Auth applies Flyway migrations only within this schema. Configure `AUTH_DB_URL`, `AUTH_DB_USERNAME`, and `AUTH_DB_PASSWORD` on Auth with an account limited to that schema. Required Auth variables: `JWT_ISSUER_URI`, `JWT_KEY_ID`, `JWT_PRIVATE_KEY_PEM`, `JWT_PUBLIC_KEY_PEM`, `OIDC_CLIENT_ID`, `OIDC_REDIRECT_URI`, `OIDC_POST_LOGOUT_REDIRECT_URI`, `AUTH_CORS_ALLOWED_ORIGINS`, `AUTH_RATE_LIMIT_HMAC_KEY`, `PAYROLL_SERVICE_CLIENT_ID`, and `PAYROLL_SERVICE_CLIENT_SECRET_HASH`. Optionally provide both `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD_HASH` exactly once to create the first administrator. Create the Payroll client secret and matching BCrypt hash with the local hash helper described in [SECURITY.md](SECURITY.md); store raw secret only in Payroll's secret variables and its hash only in Auth's secret variables.

Set the same issuer on Gateway and services; make Auth's JWKS endpoint reachable from the service network. Set Gateway `CORS_ALLOWED_ORIGINS` and Auth `AUTH_CORS_ALLOWED_ORIGINS` to the exact Vercel origin, no wildcard or path. Give Gateway an HTTPS public domain. Railway service variables should reference encrypted secret variables; do not place any secret in `.railway/railway.ts`.

The checked-in Railway config health-checks `/actuator/health`. The services expose only Actuator `health` and `info` endpoints. Confirm the health check succeeds before connecting the frontend. Before starting attendance and payroll for the first time, apply the matching table definitions in `deployment/mysql/init.sql` to their respective schemas using a database administrator. The services use Hibernate schema validation and will fail startup if a table or column is missing. Review SQL changes and back up production databases before applying future schema updates.

## Vercel: frontend

Create a Vercel project rooted at `hrmsFrontend/hrmsFrontend`. The checked-in `vercel.json` selects `npm ci`, `npm run build`, the `dist` output, and an SPA fallback. Set:

| Variable | Value |
| --- | --- |
| `VITE_API_URL` | `https://<gateway-public-host>` |
| `VITE_AUTH_URL` | `https://<auth-public-host>` |
| `VITE_OIDC_CLIENT_ID` | Same public client id as `OIDC_CLIENT_ID` |

Vite embeds these public URLs at build time, so trigger a new Vercel build after changing them. The Auth registered client's redirect URI and post-logout URI must exactly match the Vercel origin and `/login/callback` and `/login`. Add the exact Vercel origin to both CORS lists. Preview deployments have different origins; allow only specific preview origins intentionally.

## Local container deployment

For local end-to-end startup, copy `.env.hrms.example` to `.env.hrms`, generate unique values for every placeholder (including a 3072-bit RSA signing pair, HMAC rate-limit key, BCrypt service-client hash, and optional bootstrap admin hash), and run:

```powershell
docker compose --env-file .env.hrms -f docker-compose.hrms.yml up --build
```

Compose starts MySQL, secured Eureka, Auth, Attendance, Payroll, Gateway, and the static frontend. It creates `hrms_auth_db` on a fresh MySQL volume and Flyway creates Auth tables there. It binds the ports documented in [README.md](README.md). It does not alter the unrelated JWT demo Compose files or existing data volume contents. `SESSION_COOKIE_SECURE=false` is for local HTTP only; set it to true behind HTTPS.

## Release checklist

- Configure unique, strong DB credentials in Railway's secret variables, with schema-scoped application grants.
- Use separate production database schemas and backups.
- Apply and review the schema SQL before starting services.
- Restrict database access to application services.
- Set exact frontend CORS origins; do not use a wildcard.
- Confirm each Railway health check and Eureka registration.
- Check gateway employee, attendance, and payroll routes using non-sensitive test data.
- Confirm Vercel `VITE_API_URL` points to the gateway's HTTPS URL.
- Keep authorization codes, access tokens, and JWT signing material private. Production publishing requires resolved certificate/privacy and historical credential findings documented in the pre-push audit.
