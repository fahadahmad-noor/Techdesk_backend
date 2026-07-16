# TechDesk — Multi-Tenant ITSM Platform

TechDesk is a multi-tenant IT Service Management (ITSM) platform built as a set of Spring Boot
microservices. Each tenant (company) gets a dedicated PostgreSQL schema, enforced at the Hibernate
connection level, so ticketing, asset, and user data never cross tenant boundaries.

This repository is under active development against a phased internal roadmap
(`Resourcess/roadmap_text.txt`). **Weeks 1–2 of that roadmap (infrastructure, auth, tenant
onboarding, RBAC, and the ticket engine) are implemented and verified.** Weeks 3–4 (assets, gadget
requests, notifications, SLA, reporting, and audit services) exist only as empty service
skeletons with their database schemas pre-created — no business logic yet.

## Architecture

```
                         ┌──────────────────┐
                         │   API Gateway     │  :8080
                         │ (JWT verification,│
                         │  tenant routing)  │
                         └────────┬──────────┘
                                  │
        ┌───────────────┬────────┼────────┬───────────────┐
        ▼               ▼        ▼        ▼               ▼
  auth-service   tenant-service  ticket-service  user-service   ...
        │               │        │        │               │
        └───────────────┴────────┴────────┴───────────────┘
                                  │
                         ┌────────▼─────────┐
                         │   PostgreSQL 15   │
                         │ schema-per-tenant │
                         └───────────────────┘

  eureka-server (:8761) — service discovery for all of the above
  redis          — refresh-token storage
  mailhog (:8025) — local SMTP capture for onboarding/invite emails
```

### Service modules

| Service | Responsibility | Status |
|---|---|---|
| `eureka-server` | Service discovery | Implemented |
| `api-gateway` | Routing, tenant resolution (subdomain + verified JWT fallback), gateway-level RBAC | Implemented |
| `auth-service` | Login/refresh/logout, password reset, JWT issuance, replay-attack detection | Implemented |
| `tenant-service` | Tenant onboarding, dynamic schema provisioning, Flyway migration per tenant | Implemented |
| `user-service` | User/role/department management, RBAC permission evaluation, invite-acceptance flow | Implemented |
| `ticket-service` | Ticket CRUD, status state machine, priority engine, auto-assignment engine | Implemented |
| `asset-service`, `gadget-service`, `file-service`, `notification-service`, `sla-service`, `report-service`, `audit-service` | Roadmap Weeks 3–4 | Schema only — no business logic |
| `techdesk-common` | Shared multi-tenancy (Hibernate SPI), JWT parsing, exception handling, permission SPI | Implemented |

### Multi-tenancy model

Each tenant is a PostgreSQL schema (`tenant_<name>`), provisioned on tenant creation via a
programmatic Flyway run. Three cooperating mechanisms enforce isolation on every request:

1. **`TenantSchemaResolver`** — tells Hibernate which schema a session should connect to, resolved
   from a `ThreadLocal` set by the JWT filter (or a request-scoped interceptor for the few
   endpoints that must work before a JWT exists, such as accepting an invite).
2. **`TenantConnectionProvider`** — switches the physical connection's `search_path` accordingly.
3. **`TenantIsolationGuard`** — a Hibernate `StatementInspector` that inspects every SQL statement
   at execution time and throws if it references a schema other than the one resolved for the
   current request. Breaches are persisted to `public.audit_logs` for investigation.

### RBAC — three enforcement layers

- **Gateway**: verifies the JWT signature and rejects requests with a missing/invalid token or an
  insufficient role for role-restricted routes (e.g. `/api/tenants/**` requires `SUPER_ADMIN`).
- **Service layer**: a `@RequiresPermission` annotation + AOP aspect checks the caller's effective
  permission set (role grants with per-user overrides) before the method executes.
- **Database**: PostgreSQL row-level security policies on tenant-scoped tables.

## Tech stack

| Layer | Technology |
|---|---|
| Language / runtime | Java 17 |
| Framework | Spring Boot 3.2.5, Spring Cloud 2023.0.1 (Gateway, Eureka) |
| Database | PostgreSQL 15, Hibernate 6, Spring Data JPA, Flyway |
| Auth | JWT (HMAC-signed), Spring Security, BCrypt (cost factor 12) |
| Infrastructure | Docker Compose, Redis, MailHog (local SMTP capture) |
| Testing | JUnit 5, Mockito, AssertJ |

## Local development setup

Requirements: Docker Desktop. (A local JDK/Maven install is optional — the build can run entirely
inside a Maven container, see below.)

### 1. Configure environment variables

Copy `.env.example` to `.env` in the repository root and fill in real values. `.env` is
git-ignored — never commit it.

```bash
cp .env.example .env
```

### 2. Build all services

If you have Maven installed locally:

```bash
mvn clean package -DskipTests
```

Without a local Maven/JDK install, build inside a container instead (the Dockerfiles expect a
pre-built `target/*.jar` per service, so this step must run before `docker compose build`):

```bash
docker run --rm -v "$(pwd):/app" -w /app -v maven_repo:/root/.m2 \
  maven:3.9-eclipse-temurin-17 mvn -q -DskipTests package
```

### 3. Start the stack

```bash
docker compose up -d --build
```

### 4. Verify

| Service | URL |
|---|---|
| Eureka registry | http://localhost:8761 |
| API Gateway | http://localhost:8080 |
| MailHog (view onboarding/invite emails) | http://localhost:8025 |

Check every container is healthy:

```bash
docker compose ps
```

## Testing

```bash
mvn test -pl services/ticket-service -am
```

Most tests are pure unit tests or Mockito-based slice tests and run without external
dependencies. A small number of integration tests require a live PostgreSQL instance reachable at
`localhost:5432` with the expected schema fixtures already provisioned — these are skipped in a
plain `mvn test` run without that environment.

## Roadmap

Implementation tracks `Resourcess/roadmap_text.txt`. Weeks 3–4 (asset management, gadget request
workflow, file service, notifications, SLA engine, reporting, audit service, security hardening,
CI/CD) are not yet implemented beyond their database schemas.

---
Internal project — Adept Tech Solutions.
