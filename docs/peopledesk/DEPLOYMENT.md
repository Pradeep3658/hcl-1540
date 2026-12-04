# PeopleDesk deployment guide

This guide configures Railway services and a Vercel frontend. It does not create or deploy cloud resources. Never commit `.env` files or paste live credentials into source control.

## Railway: backend services

The repository uses Railway's current project-level `.railway/railway.ts` IaC format to describe four services. Railway has deprecated per-service `railway.json`/`railway.toml` for new services, so use `railway config plan` to review the proposed resources before applying anything. The configuration describes the services but does not provision a database or set secrets. [Railway IaC guide](https://docs.railway.com/infrastructure-as-code) [Railway migration notice](https://docs.railway.com/config-as-code).

Install the pinned IaC dependencies with `npm ci --prefix .railway`, install Railway CLI, authenticate with `railway login`, link the intended project/environment with `railway link`, then run `railway config plan` from the repository root. Review its service list before `railway config apply`; applying creates or updates cloud resources. No plan or apply was run for this repository.

Use a Railway MySQL service or an external managed MySQL instance. Configure its hostname, port, username, and password as Railway variables. Railway's MySQL service exposes `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, and `MYSQLPASSWORD` variables; use Railway variable references or copy these values into the application's service variables. [Railway MySQL guide](https://docs.railway.com/databases/mysql).

The IaC file assigns `PORT=8761` for Eureka, `8081` for attendance, `8082` for payroll, and `8080` for gateway. Provide the Eureka private domain, then set `EUREKA_DEFAULT_ZONE=http://${{ hrmseurekaserver.RAILWAY_PRIVATE_DOMAIN }}:8761/eureka/` on attendance, payroll, and gateway (adjust the reference if the service has a different name). Ensure services can reach the registry over Railway's private network.

Set these variables on the attendance service:

| Variable | Value |
| --- | --- |
| `DB_URL` | `jdbc:mysql://${{ <mysql-service>.MYSQLHOST }}:${{ <mysql-service>.MYSQLPORT }}/hrms_attendance_db` |
| `DB_USERNAME` | `${{ <mysql-service>.MYSQLUSER }}` |
| `DB_PASSWORD` | `${{ <mysql-service>.MYSQLPASSWORD }}` as a Railway variable reference |
| `EUREKA_DEFAULT_ZONE` | Eureka private URL ending `/eureka/` |
| `JPA_SHOW_SQL` | `false` |

Set the same variables on payroll, with `hrms_payroll_db` as the database name. Create both schemas and apply the matching SQL definitions from `deployment/mysql/init.sql` using an administrator connection. Set `EUREKA_DEFAULT_ZONE` on the gateway and set `CORS_ALLOWED_ORIGINS` to the exact Vercel production origin, such as `https://your-project.vercel.app`. Do not include a trailing path. Generate a public domain for the gateway; keep Eureka and service management endpoints private where possible.

The checked-in Railway config health-checks `/actuator/health`. The services expose only Actuator `health` and `info` endpoints. Confirm the health check succeeds before connecting the frontend. Before starting attendance and payroll for the first time, apply the matching table definitions in `deployment/mysql/init.sql` to their respective schemas using a database administrator. The services use Hibernate schema validation and will fail startup if a table or column is missing. Review SQL changes and back up production databases before applying future schema updates.

## Vercel: frontend

Create a Vercel project rooted at `hrmsFrontend/hrmsFrontend`. The checked-in `vercel.json` selects `npm ci`, `npm run build`, the `dist` output, and an SPA fallback. Set:

| Variable | Value |
| --- | --- |
| `VITE_API_URL` | `https://<gateway-public-host>` |

Vite embeds this value at build time, so trigger a new Vercel build after changing it. Add the resulting exact Vercel origin to the gateway's `CORS_ALLOWED_ORIGINS` and redeploy the gateway. Preview deployments have different origins; add only the specific preview origin(s) that should be allowed.

## Local container deployment

For local end-to-end startup, copy `.env.hrms.example` to `.env.hrms`, replace its placeholder passwords, and run:

```powershell
docker compose --env-file .env.hrms -f docker-compose.hrms.yml up --build
```

Compose starts MySQL, Eureka, the attendance and payroll services, the gateway, and the static frontend. It binds the ports documented in [README.md](README.md). It does not alter the unrelated JWT demo Compose files.

## Release checklist

- Configure unique, strong DB credentials in Railway's secret variables.
- Use separate production database schemas and backups.
- Apply and review the schema SQL before starting services.
- Restrict database access to application services.
- Set exact frontend CORS origins; do not use a wildcard.
- Confirm each Railway health check and Eureka registration.
- Check gateway employee, attendance, and payroll routes using non-sensitive test data.
- Confirm Vercel `VITE_API_URL` points to the gateway's HTTPS URL.
- Add authentication/authorization and a planned database migration strategy before storing real employee or payroll data.
