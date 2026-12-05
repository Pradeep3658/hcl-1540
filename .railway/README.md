# Railway project configuration

This Infrastructure as Code file describes five Railway services backed by the Dockerfiles in this repository. It does not include a database resource because the database provider/region has not been selected. It supplies no credentials, account bootstrap values, signing keys, database variables, or public domains.

Install the Railway IaC package with `npm install --prefix .railway`, authenticate and link a Railway project, then run `railway config plan` from the repository root. Review the plan before applying it. **Do not run `railway config apply` until the service list and environment are intentionally approved.** The plan may create or update cloud service resources; no cloud resources were created while preparing this file.

After creating services, configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` on attendance and payroll; apply `deployment/mysql/init.sql` to the corresponding schemas. Configure `EUREKA_DEFAULT_ZONE` on each client as `http://<Eureka private domain>:8761/eureka/`. Configure `CORS_ALLOWED_ORIGINS` on gateway with the exact Vercel production origin.
