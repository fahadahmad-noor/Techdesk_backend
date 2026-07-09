# 🚀 TechDesk: Next-Generation ITSM Platform

![Tech Stack](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue) ![Docker](https://img.shields.io/badge/Docker-Compose-blueviolet) ![Microservices](https://img.shields.io/badge/Architecture-Microservices-red)

## ✨ Overview

**TechDesk** is a state-of-the-art, production-grade Multi-Tenant IT Service Management (ITSM) platform designed for immense scale and uncompromising security.

Built entirely on a highly decoupled microservices architecture, TechDesk provides fully isolated PostgreSQL schema-level data separation for every tenant (company). It enables secure processing of employee IT support tickets, asset tracking, complex Role-Based Access Control (RBAC), and automated SLA enforcement.

## 🌟 Cutting-Edge Features

*   **🛡️ True Zero-Bleed Multi-Tenancy**: Implements custom Hibernate `MultiTenantConnectionProvider` and `StatementInspector` guards. Cross-tenant data bleed is structurally impossible at the SQL connection level.
*   **🧠 Intelligent Auto-Assignment Engine**: A deterministic, weighted scoring algorithm that routes tickets to the most optimal IT staff member based on Skill Match, Availability, and Historical Experience. Includes built-in burst protection to prevent staff overload.
*   **🔒 Triple-Layer RBAC**: Impermeable access control enforced at the API Gateway (JWT Claims), the Service Layer (Method-level Security), and the Database Layer.
*   **⚡ Dynamic Priority Engine**: Highly configurable compound rule system (e.g., `Category = Security AND keyword = 'Breach'`) that automatically escalates critical issues.
*   **🔀 Concurrency Control**: Optimistic locking mechanisms guarantee data integrity when multiple IT staff members attempt to update the same ticket simultaneously.
*   **🧩 Shared Common Library**: Core multi-tenancy, security filters, and centralized exception handling are elegantly extracted into a proprietary `techdesk-common` Maven module, adhering to strict DRY principles.

---

## 🏗️ System Topology

The platform is composed of **13 independent microservices** communicating via a centralized Spring Cloud API Gateway and orchestrated using Docker Compose.

```text
[ 📱 Client / Web ]
         │
    REST / HTTPS
         ▼
[ 🛡️ API Gateway :8080 ] ──────────────────┐
         │                                 │
         ├─► [ 🔐 Auth Service ] ───────► [ ⚡ Redis ]
         ├─► [ 🏢 Tenant Service ]         │
         ├─► [ 🎫 Ticket Service ]         │
         └─► [ 🧩 10 Other Services ]      │
                                           │
            (Service Discovery)            │
[ 🧭 Eureka Registry :8761 ] ◄─────────────┘
                                           │
[ 🐘 PostgreSQL :5432 ] ◄──────────────────┘
  (Strict Schema-per-tenant)
```

### Microservice Ecosystem
1.  **`api-gateway`**: Centralized entry point, JWT validation, and edge security.
2.  **`eureka-server`**: Service registry for dynamic discovery.
3.  **`auth-service`**: Stateless JWT generation, RBAC, and refresh token rotation via Redis.
4.  **`tenant-service`**: Tenant onboarding and dynamic isolated Flyway schema generation.
5.  **`ticket-service`**: Core ITSM ticketing engine with advanced routing algorithms.
6.  *(Plus 8 specialized domain services for Users, Assets, Gadgets, Files, Notifications, SLAs, Reports, and Auditing)*.

---

## 🛠️ Technology Stack

| Domain | Technology |
| :--- | :--- |
| **Core** | Java 17, Spring Boot 3.2.5, Spring Cloud 2023.0.1 |
| **Database** | PostgreSQL 15, Hibernate 6, Spring Data JPA, Flyway |
| **Security** | Asymmetric RSA JWTs, Spring Security |
| **Infrastructure** | Docker, Docker Compose, Redis, Mailhog |
| **Testing** | JUnit 5, Mockito, AssertJ, H2 Memory Database |

---

## 🚀 Local Development Setup

> [!IMPORTANT]
> Ensure you have JDK 17, Maven 3.8+, and Docker Desktop installed before proceeding.

### 1. Environment Configuration
Copy the `.env.example` file to `.env` in the root directory and populate the required database and secret values.
*(Sensitive `application.yml` configurations are intentionally excluded from version control for security).*

### 2. Build the Common Library First
Since microservices depend on the shared core library, it must be installed into your local `.m2` repository first.
```bash
mvn clean install -pl services/techdesk-common
```

### 3. Build All Microservices
```bash
mvn clean package -DskipTests
```

### 4. Spin Up the Infrastructure
```bash
docker-compose up -d --build
```

### 5. Verify the Ecosystem
*   **Eureka Registry**: [http://localhost:8761](http://localhost:8761)
*   **API Gateway**: [http://localhost:8080](http://localhost:8080)
*   **PostgreSQL Admin (pgAdmin)**: [http://localhost:5050](http://localhost:5050)
*   **Mailhog UI**: [http://localhost:8025](http://localhost:8025)

---

## 🧪 Testing

The platform enforces a rigorous testing culture, specifically around multi-tenancy and complex logic.

To run the fully-isolated integration and unit tests for the `ticket-service`:
```bash
mvn test -pl services/ticket-service
```
> [!NOTE]
> Tests are configured to run completely offline using an in-memory H2 database running in PostgreSQL compatibility mode.

---

## 🗺️ Roadmap (Upcoming Phases)

*   **Phase 5 (Messaging)**: Integration of **RabbitMQ** for asynchronous, event-driven service-to-service communication.
*   **Phase 6 (Observability)**: Implementation of Distributed Tracing (**Zipkin/OpenTelemetry**) for advanced production debugging.
*   **Phase 7 (Frontend UI)**: Development of a highly responsive, modern React.js client interface.

---
*Confidential - Adept Tech Solutions | Internal Use Only*
