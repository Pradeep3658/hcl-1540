import { defineRailway, github, group, project, service } from "railway/iac";

const repository = "Pradeep3658/hcl-1540";
const source = (rootDirectory: string) =>
  github(repository, { branch: "main", rootDirectory });

export default defineRailway(() => {
  const eureka = service("hrmseurekaserver", {
    source: source("hrmseurekaserver"),
    env: { PORT: "8761" },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 300,
  });

  const auth = service("hrmsauthservice", {
    source: source("hrmsauthservice"),
    env: { PORT: "8083", SESSION_COOKIE_SECURE: "true" },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 300,
  });

  const attendance = service("hrmsattendanceservice", {
    source: source("hrmsattendanceservice"),
    env: { PORT: "8081", JPA_DDL_AUTO: "validate", JPA_SHOW_SQL: "false" },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 300,
  });

  const payroll = service("hrmspayroll", {
    source: source("hrmspayroll"),
    env: { PORT: "8082", JPA_DDL_AUTO: "validate", JPA_SHOW_SQL: "false" },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 300,
  });

  const gateway = service("hrmsapigateway", {
    source: source("hrmsapigateway"),
    env: { PORT: "8080" },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 300,
  });

  return project("PeopleDesk HRMS", {
    resources: [group("Backend", [eureka, auth, attendance, payroll, gateway])],
  });
});
