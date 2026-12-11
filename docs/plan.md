# TransitOps — Implementation Plan: Home Page & Multi-Company Support

## Goal Description
This plan covers two major enhancements to TransitOps:
1. **Frontend Home Page (`frontend/app/page.tsx`)**: Upgrade the public landing page into a complete, company-aware entry point showcasing TransitOps modules, RBAC roles, multi-company workspace onboarding, and authenticated quick-navigation to `/dashboard`.
2. **Multiple Company Support (Multi-Tenancy)**: Introduce strict tenant isolation across the backend database schema, JWT authentication/session layer, REST APIs, and Next.js frontend so multiple companies (e.g., Company A and Company B) can register independently, manage their own users under the existing RBAC roles (`FLEET_MANAGER` as Company Admin with full access, `DISPATCHER`, `SAFETY_OFFICER`, `FINANCIAL_ANALYST`), and store/query all operational data scoped by a uniquely generated `company_id`.

---

## User Review Required

> [!IMPORTANT]
> **Company Registration & Self-Signup Behavior**: Currently `/auth/register` creates a standalone user with `Roles.DISPATCHER`. With multi-company support, every user must belong to a `Company` (`company_id` NOT NULL). -> Ok
> - New companies will register via `POST /auth/register-company` (creating the `Company` + default `FLEET_MANAGER` Admin user with full access). -> ok
> - Company Admins (`FLEET_MANAGER`) will create and manage users within their company via `/company/users` endpoints. -> OK
> - Self-signup (`/auth/register`) will require a `companyCode` (to join an existing company as `DISPATCHER`) or can be disabled in favor of admin-created users. -> ok

> [!WARNING]
> **Database Schema Changes & Existing Data**: Adding non-nullable `company_id` foreign keys and changing unique constraints on `vehicles.registration_id`, `drivers.licence_number`, and `app_settings` (from global singleton `id = 1` to one row per `company_id`) requires migrating or resetting an existing local PostgreSQL database (`transitops`). `DataSeeder` will seed a default demo company (`"TransitOps Demo"`), assign seeded entities to it, and keep the seeded `admin@transitops.local` account working. -> ok

---

## Open Questions

> [!NOTE]
> Please confirm your preference on these 3 design choices before execution:
> 1. **Company Identifier Type**: Should `company_id` be an auto-generated numeric `BIGINT` primary key (with a separate unique generated `companyCode` string like `TOPS-A1B2C3` for sharing/joining), or a `UUID` string primary key stored directly as `company_id`? *(Recommended: `BIGINT` auto-generated `id` + unique generated `companyCode` string for fast SQL joins and human-friendly sharing.)* -> Use UUID for comany code and BIGINT for company id, index the company code for fast lookup
> 2. **User Creation Flow**: Should Company Admins create team members directly with a password (`POST /company/users`) **and/or** should employees also be able to self-signup on `/signup` using a `companyCode`? *(Recommended: support both `POST /auth/register-company` on `/signup` and admin user creation `POST /company/users` in `/settings`, while allowing `/auth/register` to accept `companyCode`.)* -> Only admin should be able to create users
> 3. **Home Page Content**: Should the upgraded `/` home page keep a clean SaaS landing layout (Hero with product preview card + Features + RBAC Roles + 3-step Company Onboarding + CTA), or do you have specific sections/branding you want included?

---

## Architecture Overview

```mermaid
flowchart TD
    Company["Company (id, companyCode, name)"] --> Users["Users (company_id, role)"]
    Company --> Settings["AppSettings (company_id, depotName, rbacMatrix)"]
    Company --> Vehicles["Vehicles (company_id + regId unique)"]
    Company --> Drivers["Drivers (company_id + licenseNo unique)"]
    Company --> Trips["Trips (company_id)"]
    Company --> Maint["MaintenanceLogs (company_id)"]
    Company --> Fuel["FuelLogs (company_id)"]
    Company --> Exp["Expenses (company_id)"]
    Company --> Docs["VehicleDocuments (company_id)"]
    Users -->|JWT with email, role, companyId| AuthFilter["JWTFilter -> TenantContext"]
    AuthFilter -->|Scoped queries by companyId| Services["All Services & Controllers"]
```

---

## Proposed Changes

### Component 1: Backend Multi-Tenancy Foundation (Entity, Security, Tenant Context)

#### [NEW] `backend/src/main/java/in/th/transitops/entity/Company.java`
- JPA entity mapped to `companies`:
  - `id`: `Long` (`@Id @GeneratedValue(strategy = GenerationType.IDENTITY)`)
  - `companyCode`: `String` (`@Column(name = "company_code", unique = true, nullable = false, length = 32)`) — uniquely generated on creation (e.g., `UUID` / `COMP-XXXXXXXX`)
  - `name`: `String` (`@NotBlank`, `@Column(nullable = false)`)
  - `contactEmail`: `String`
  - `createdAt`: `Instant` (`@Column(name = "created_at", nullable = false)`)

#### [NEW] `backend/src/main/java/in/th/transitops/repos/CompanyRepository.java`
- `Optional<Company> findByCompanyCode(String companyCode)`
- `boolean existsByNameIgnoreCase(String name)`

#### [NEW] `backend/src/main/java/in/th/transitops/security/TenantContext.java`
- Utility component/helper that extracts the authenticated `Users` from `SecurityContextHolder.getContext().getAuthentication()`:
  - `currentUser()` -> returns authenticated `Users` (throws `InvalidCredentialsException` if unauthenticated).
  - `currentCompanyId()` -> returns `currentUser().getCompany().getId()`.
  - `currentCompany()` -> returns `currentUser().getCompany()`.
- Never accepts `companyId` from client query params or request bodies.

#### [MODIFY] `backend/src/main/java/in/th/transitops/entity/Users.java`
- Add `@ManyToOne(optional = false, fetch = FetchType.LAZY)` `@JoinColumn(name = "company_id", nullable = false)` `private Company company;`
- Add helper `getCompanyId()` or ensure eager/safe access when loading `UserDetails` in `UserService.loadUserByUsername`.

#### [MODIFY] `backend/src/main/java/in/th/transitops/service/JWTService.java`
- Add `COMPANY_ID_CLAIM = "COMPANY_ID"` to both access and refresh token claims (`createAccessToken(email, role, companyId)` and `createRefreshToken(email, role, companyId)`).
- Add `extractCompanyId(String token)` helper.

#### [MODIFY] `backend/src/main/java/in/th/transitops/filter/JWTFilter.java`
- Validate that `token` email and `COMPANY_ID` claim match the loaded `Users` entity's `company.getId()`.

#### [MODIFY] `backend/src/main/java/in/th/transitops/dto/UsersDto.java`
- Include company metadata on user payloads returned by `/auth/login`, `/auth/register*`, `/auth/me`, and `/company/users`:
  ```java
  public record UsersDto(
          long id,
          String name,
          String email,
          Roles role,
          long companyId,
          String companyName,
          String companyCode
  )
  ```

---

### Component 2: Company Registration, User Management & Auth Endpoints

#### [NEW] `backend/src/main/java/in/th/transitops/dto/RegisterCompanyRequest.java`
- Fields: `companyName` (`@NotBlank`), `name` (`@NotBlank`), `email` (`@NotBlank @Email`), `password` (`@NotBlank @Size(min = 6)`).

#### [NEW] `backend/src/main/java/in/th/transitops/dto/CompanyUserRequest.java` & `CompanyResponse.java`
- `CompanyUserRequest`: `name`, `email`, `password`, `role` (`@NotNull Roles`).
- `CompanyResponse`: `id`, `companyCode`, `name`, `contactEmail`, `createdAt`.

#### [MODIFY] `backend/src/main/java/in/th/transitops/dto/RegisterRequest.java`
- Add optional/required `companyCode` so self-registered users join the intended company as `Roles.DISPATCHER` rather than an arbitrary tenant.

#### [MODIFY] `backend/src/main/java/in/th/transitops/controller/AuthController.java` & `UserService.java`
- Add `POST /auth/register-company`:
  - Creates a new `Company` with a uniquely generated `companyCode`.
  - Creates the initial Admin user (`Roles.FLEET_MANAGER` — full RBAC access).
  - Initializes default `AppSettings` for that `Company` (with `depotName = companyName` and default RBAC matrix).
  - Returns `201 Created` with `Access_Token`, `Refresh_Token` headers and `UsersDto` body.
- Update `POST /auth/register` to resolve `Company` by `companyCode` (returning `404`/`400` if invalid) and assign `Roles.DISPATCHER`.
- Update `POST /auth/refresh` to preserve `companyId` in rotated tokens.

#### [NEW] `backend/src/main/java/in/th/transitops/controller/CompanyController.java` & `CompanyService.java`
- `GET /company` (authenticated): return current company details (`CompanyResponse`).
- `PATCH /company` (`FLEET_MANAGER` only): update company name / contact email.
- `GET /company/users` (`FLEET_MANAGER` only): list all users belonging to `currentCompanyId()`.
- `POST /company/users` (`FLEET_MANAGER` only): create a user under `currentCompanyId()` with any valid `Roles` (`FLEET_MANAGER`, `DISPATCHER`, `SAFETY_OFFICER`, `FINANCIAL_ANALYST`).
- `PATCH /company/users/{id}/role` (`FLEET_MANAGER` only): update a user's role within `currentCompanyId()` (reject cross-company user IDs with `404`).
- `DELETE /company/users/{id}` (`FLEET_MANAGER` only): delete a user within `currentCompanyId()` (prevent deleting self).

#### [MODIFY] `backend/src/main/java/in/th/transitops/security/SecurityConfig.java`
- Permit `/auth/**` (including `/auth/register-company`).
- Restrict `PATCH /company`, `/company/users`, `/company/users/**` to `Roles.FLEET_MANAGER`.
- Keep existing role-based write rules across vehicles, drivers, trips, maintenance, fuel-logs, expenses, and settings.

---

### Component 3: Tenant-Scoped Entities, Repositories & Services

Every domain entity will store `company_id` (`@ManyToOne(optional = false) @JoinColumn(name = "company_id", nullable = false)`), and every repository/service will filter all reads, aggregations, uniqueness checks, and mutations by `companyId`.

#### Entities & Unique Constraints
- **[MODIFY] `Vehicle.java`**: Add `company` (`company_id`). Change unique constraint from `(registration_id)` to `(company_id, registration_id)`.
- **[MODIFY] `Driver.java`**: Add `company` (`company_id`). Change unique constraint from `(licence_number)` to `(company_id, licence_number)`.
- **[MODIFY] `Trip.java`**: Add `company` (`company_id`).
- **[MODIFY] `MaintenanceLog.java`**: Add `company` (`company_id`).
- **[MODIFY] `FuelLog.java`**: Add `company` (`company_id`).
- **[MODIFY] `Expense.java`**: Add `company` (`company_id`).
- **[MODIFY] `VehicleDocument.java`**: Add `company` (`company_id`).
- **[MODIFY] `AppSettings.java`**: Replace `@Id private long id = SINGLETON_ID` with auto-generated `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)` + `@OneToOne(optional = false) @JoinColumn(name = "company_id", unique = true, nullable = false) private Company company`.

#### Repositories & Specifications
- **[MODIFY] `ResourceSpecs.java`**: Add `hasCompany(long companyId)` specification (`cb.equal(root.get("company").get("id"), companyId)`).
- **[MODIFY] `VehicleRepository.java`**: Scope `findByIdAndCompanyId`, `findByIdForUpdateAndCompanyId`, `findByRegIdAndCompanyId`, `countByCompanyIdAndStatus`, `findByCompanyIdAndStatus`, `findDistinctTypesByCompanyId`, `findDistinctRegionsByCompanyId`.
- **[MODIFY] `DriverRepository.java`**: Scope `findByIdAndCompanyId`, `findByIdForUpdateAndCompanyId`, `findByLicenseNoAndCompanyId`, `countByCompanyIdAndStatus`, `findByCompanyIdAndStatus`, `findByCompanyIdAndExpiryBetweenOrderByExpiryAsc`.
- **[MODIFY] `TripRepository.java`**: Scope `findByIdAndCompanyId`, `findByIdForUpdateAndCompanyId`, `findByCompanyIdAndLifecycle`, `findByCompanyIdAndLifecycleInOrderByIdDesc`, `findRecentByCompanyId`, `countByCompanyIdAndDriverId`, `countByCompanyIdAndDriverIdAndLifecycle`.
- **[MODIFY] `MaintenanceLogRepository.java`**: Scope `findByIdAndCompanyId`, `findByIdForUpdateAndCompanyId`, `sumCostByCompanyId`, `sumCostByCompanyIdAndVehicleId`.
- **[MODIFY] `FuelLogRepository.java`**: Scope `findByIdAndCompanyId`, `sumCostByCompanyId`, `sumLitersByCompanyId`, `sumCostByCompanyIdAndVehicleId`.
- **[MODIFY] `ExpenseRepository.java`**: Scope `findByIdAndCompanyId`.
- **[MODIFY] `VehicleDocumentRepository.java`**: Scope `findByCompanyIdAndVehicleIdOrderByUploadedAtDesc`, `findByIdAndCompanyId`.
- **[MODIFY] `AppSettingsRepository.java`**: Add `Optional<AppSettings> findByCompanyId(long companyId)`.

#### Services & Controllers
- Update `VehicleService`, `DriverService`, `TripService`, `MaintenanceService`, `FuelLogService`, `ExpenseService`, `DashboardService`, `AnalyticsService`, `ReportService`, `SettingsService`, `VehicleDocumentService`, `LicenseReminderService`, `SearchController`, `DepotController`, and `RegionController` to inject `TenantContext` and enforce `companyId` scoping on every read, create, CSV import, update, and delete.
- Enforce cross-entity tenant checks on writes (e.g., creating a `Trip` verifies both `Vehicle` and `Driver` belong to the caller's `companyId`; creating `MaintenanceLog`/`FuelLog`/`Expense`/`VehicleDocument` verifies referenced entities belong to the caller's `companyId`).
- Update `DataSeeder` to seed a default demo `Company`, link the seeded `admin@transitops.local` user, `AppSettings`, vehicles, and drivers to that company.

---

### Component 4: Frontend Home Page (`frontend/app/page.tsx`)

#### [MODIFY] `frontend/app/page.tsx`
- **Sticky Navigation**:
  - If signed in: show company badge, `"Go to Dashboard"` button, and theme toggle.
  - If signed out: show `"Sign In"` and `"Register Company"` buttons + theme toggle.
- **Hero Section**:
  - Headline, subheading, and dual CTAs (`"Register Your Company"` -> `/signup`, `"Sign In"` -> `/login`, or `"Open Dashboard"` when signed in).
  - Right/bottom illustrative preview panel showing multi-company workspace isolation, live fleet KPI snapshot cards, and trip lifecycle flow (`Draft -> Dispatched -> Completed`).
- **Core Modules Grid**:
  - Fleet Registry, Driver Compliance, Smart Dispatch, Maintenance Workflow, Fuel & Expenses, Analytics & CSV Reports.
- **Role-Based Access & Multi-Company Section**:
  - Cards explaining the 4 RBAC roles (`Fleet Manager / Admin`, `Dispatcher`, `Safety Officer`, `Financial Analyst`) and isolated company workspaces.
- **3-Step Onboarding Strip + CTA & Footer**:
  - Step 1: Register your company (Admin created automatically) -> Step 2: Add your team with role-based permissions -> Step 3: Manage vehicles, drivers, trips, and costs in isolation.

---

### Component 5: Frontend Multi-Company Support & Team Management

#### [MODIFY] `frontend/lib/types.ts` & `frontend/lib/api.ts`
- Add `companyId: number`, `companyName: string`, `companyCode?: string` to `SessionUser`.
- Add `Company` and `CompanyUser` interfaces.
- Add endpoints to `API_ENDPOINTS`:
  - `auth.registerCompany: "/auth/register-company"`
  - `company.profile: "/company"`
  - `company.users: "/company/users"`
  - `company.userRole: (id) => "/company/users/" + id + "/role"`
  - `company.userById: (id) => "/company/users/" + id`

#### [MODIFY] `frontend/context/auth-context.tsx` & `frontend/app/signup/page.tsx`
- Add `registerCompany(companyName, name, email, password)` to `AuthContext`.
- Update `/signup` with a clean two-mode toggle:
  - **Create Company Workspace** (default): Company Name, Admin Name, Email, Password -> calls `POST /auth/register-company` and logs in as Company Admin (`FLEET_MANAGER`).
  - **Join Existing Company**: Company Code, Name, Email, Password -> calls `POST /auth/register` as `DISPATCHER`.

#### [MODIFY] `frontend/components/topbar.tsx`
- Display the active company name (`user.companyName`) alongside the user's name and role badge.

#### [MODIFY] `frontend/app/settings/page.tsx`
- Add **Company Profile & Code** card (view/copy `companyCode`, edit `companyName` / `contactEmail` for `FLEET_MANAGER`).
- Add **Team & Users** management section (visible to `FLEET_MANAGER`):
  - List company users (`GET /company/users`).
  - "+ Add User" dialog (`POST /company/users` with Name, Email, Password, Role select).
  - Change user role (`PATCH /company/users/{id}/role`) and remove user (`DELETE /company/users/{id}`).

---

## Verification Plan

### Automated Tests
1. **Backend Unit & Integration Tests (`$env:JAVA_HOME = "C:\Program Files\Java\jdk-25.0.5"; cd backend; ./mvnw test`)**:
   - **New Multi-Tenancy Integration Tests (`MultiTenancyIntegrationTest.java`)**:
     - Register Company A and Company B via `POST /auth/register-company`, verify unique `companyId`/`companyCode`, verify both default admins receive `FLEET_MANAGER`.
     - Verify Company A's vehicles, drivers, trips, maintenance logs, fuel logs, expenses, settings, analytics, and global search are completely invisible to Company B (and cross-company ID access returns `404`).
     - Verify same vehicle registration ID and driver license number can exist independently in Company A and Company B without conflict, while duplicates within the same company still return `409 Conflict`.
     - Verify Company A Admin can create a `DISPATCHER` / `SAFETY_OFFICER` / `FINANCIAL_ANALYST` user via `POST /company/users` and that RBAC permissions are enforced inside Company A while Company B stays isolated.
   - Run full Maven test suite (all existing 31 tests + new multi-tenancy tests).
2. **Frontend Build & Lint (`cd frontend; npm run build; npm run lint`)**:
   - Verify TypeScript compilation, production Next.js build, and ESLint pass with 0 errors.

### Manual Verification
1. Start PostgreSQL, run backend (`./mvnw spring-boot:run`), and start frontend (`npm run dev`).
2. Visit `http://localhost:3000/` to verify the new Home Page (light and dark modes, responsive layout, CTAs).
3. Register Company A via `/signup`, add a vehicle and driver, and create a team user with `DISPATCHER` role in `/settings`.
4. Register Company B in a separate browser/incognito session via `/signup` and confirm Company B sees an empty workspace with zero access to Company A's data.
