# TransitOps

TransitOps is a multi-company fleet and logistics operations platform. Each company registers an isolated workspace scoped by `companyId` and manages its own fleet, drivers, trips, maintenance logs, fuel & expenses, analytics, and team members using role-based access control (RBAC).

---

## Tech Stack

- **Backend**: Java 25, Spring Boot 4.1.0, Spring Data MongoDB, Spring Security (JWT access & refresh tokens), SpringDoc OpenAPI, OpenCSV
- **Frontend**: Next.js 16.2.10, React 19, TypeScript, Tailwind CSS v4, React Hook Form + Zod, Recharts
- **Database**: MongoDB 7 (embedded MongoDB via Flapdoodle for tests)

---

## Features & Modules

- **Multi-Company Tenant Isolation**: Separate company workspaces (`Company` with unique `companyCode` and numeric `companyId`), isolated registries, settings, and reporting.
- **RBAC Roles**:
  - `FLEET_MANAGER` (Company Admin — full access, team management, settings)
  - `DISPATCHER` (trip creation/dispatching and maintenance operations)
  - `SAFETY_OFFICER` (driver compliance, license expiry tracking, safety audits)
  - `FINANCIAL_ANALYST` (fuel logs, expenses, analytics, CSV exports)
- **Core Modules**:
  - Fleet Registry & Vehicle Documents (`/fleet`)
  - Driver Compliance & License Expiry Alerts (`/drivers`)
  - Smart Trip Dispatching & Lifecycle Pipeline (`/trips`)
  - Maintenance Tracking (`/maintenance`)
  - Fuel Logs & Expenses (`/fuel-expenses`)
  - Executive Dashboard & Analytics with CSV Reports (`/dashboard`, `/analytics`)
  - Company Profile, Team Users & Settings (`/settings`)

---

## Run with Docker Compose

Prerequisites: [Docker](https://www.docker.com/) with Docker Compose and an external MongoDB instance (such as MongoDB Atlas).

1. Copy the sample environment file and set `MONGO_URI` to your MongoDB Atlas connection string (plus customize secrets/ports as needed):
   ```bash
   cp .env.example .env
   ```
   > **Note**: `MONGO_URI` is required when running with Docker Compose, and `JWT_SECRET` must be at least 32 bytes long.

2. Build and start the Spring Boot backend and Next.js frontend:
   ```bash
   docker compose up --build
   ```

3. Access the services:
   - **Frontend**: `http://localhost:3000`
   - **Backend API**: `http://localhost:8080`
   - **Swagger UI / OpenAPI**: `http://localhost:8080/swagger-ui.html` (spec at `/v3/api-docs`)

4. Stop services:
   ```bash
   docker compose down
   ```

---

## Local Development (Without Docker)

### Prerequisites
- Java 25 (`JAVA_HOME` pointing to JDK 25)
- Node.js 20+ (Node 22 recommended)
- Running MongoDB instance (e.g., `mongodb://localhost:27017/transitops`)

### 1. Backend (`backend/`)

Set the required environment variables used in [application.properties](backend/src/main/resources/application.properties):

**PowerShell:**
```powershell
$env:MONGO_URI = "mongodb://localhost:27017/transitops"
$env:JWT_SECRET = "TransitOPS-development-secret-key-change-me-0123456789abcdef"
cd backend
./mvnw spring-boot:run
```

**Bash:**
```bash
export MONGO_URI="mongodb://localhost:27017/transitops"
export JWT_SECRET="TransitOPS-development-secret-key-change-me-0123456789abcdef"
cd backend
./mvnw spring-boot:run
```

Run backend unit and integration tests (uses embedded MongoDB, no local `mongod` required):
```bash
cd backend
./mvnw test
```

### 2. Frontend (`frontend/`)

Ensure `frontend/.env` points to the backend URL:
```env
NEXT_PUBLIC_BACKEND_URL=http://localhost:8080
```

Install dependencies and start the dev server:
```bash
cd frontend
npm install
npm run dev
```

Useful frontend checks:
```bash
npm run build
npm run lint
```

---

## Seeded Demo Data

On startup against an empty database, [DataSeeder](backend/src/main/java/in/th/transitops/config/DataSeeder.java) creates a demo company (`TransitOps Demo`, code `TOPS-DEMO`) with sample vehicles, drivers, and a default admin account:

- **Email**: `admin@transitops.local`
- **Password**: `Admin@123`
- **Role**: `FLEET_MANAGER`

You can also register a brand-new company workspace from `/signup`.

---

## Project Structure

```text
TransitOPS/
├── backend/                 # Spring Boot 4 + MongoDB REST API
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
├── frontend/                # Next.js 16 + TypeScript web app
│   ├── Dockerfile
│   ├── package.json
│   └── app/
├── docs/                    # Project specification, tasks, and implementation plans
├── docker-compose.yml       # Full stack orchestration (backend + frontend, external MongoDB)
├── .env.example             # Sample Docker Compose environment variables
└── README.md
```
