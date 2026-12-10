# TransitOps — Backend Pending Tasks

Scope: **backend only** (`backend/`, Spring Boot). Generated from `docs/TransitOps_PS.md`.
Only gaps are listed below. Already present (but incomplete): `/auth/register`, `/auth/login`, `POST /dashboard/`, vehicle/driver CSV import + status reads, `GET /trips/live`, trip bulk CSV import, `PUT /trips/{id}/complete`, `PUT /trips/{id}/cancel`.

---

## 1. Missing APIs

### 1.1 Authentication & session

- [ ] `GET /auth/me` — return the authenticated user (id, name, email, role) from the token/session.
- [ ] `POST /auth/logout` — invalidate/clear server-side session state if any; at minimum a valid no-op 200/204 endpoint.
- [ ] `POST /auth/refresh` — accept the refresh token that is already issued and return a new access token.
- [ ] `POST /auth/forgot-password` — accept `{ email }`, issue reset token.
- [ ] `POST /auth/reset-password` — accept `{ token, new_password }`.
- [ ] Fix `POST /auth/login` to return `200 OK` instead of `201 Created`.
- [ ] Remove client-controlled `role` from registration input (or ignore it server-side and force a safe default) to stop self-assigned privileged roles.

### 1.2 Dashboard

- [ ] `GET /dashboard/summary` — single aggregate response with all 7 KPIs: Active Vehicles, Available Vehicles, Vehicles in Maintenance, Active Trips, Pending Trips, Drivers On Duty, Fleet Utilization %.
- [ ] Support query params `vehicleType`, `status`, `region` on the dashboard summary.
- [x] `GET /vehicles/types` — distinct vehicle types.
- [ ] `GET /regions` — distinct regions (requires a `region` field on vehicles).
- [ ] `GET /trips/recent?limit=N` — recent trips with vehicle/driver display names and ETA.
- [ ] `GET /vehicles/status-breakdown` — counts per vehicle status (or include in `/dashboard/summary`).

### 1.3 Vehicles

- [x] `GET /vehicles` — list all vehicles with `search`, `type`, `status` filters and pagination/sorting.
- [x] `POST /vehicles` — create a vehicle from `VehicleRequest` (currently only CSV import exists).
- [x] `GET /vehicles/{id}` — fetch one vehicle.
- [x] `PUT /vehicles/{id}` — update a vehicle.
- [x] `DELETE /vehicles/{id}` — delete a vehicle (or soft-delete/retire if referential integrity requires it).
- [ ] `POST /vehicles/{id}/retire` — explicit retirement transition that also blocks dispatch.

### 1.4 Drivers

- [x] `GET /drivers/status-summary` — counts per driver status (or derive from list endpoint).
- [ ] `GET /depots` — source/destination options used by the trip dispatcher.

### 1.5 Trips

- [ ] `POST /trips` — create a trip from `TripRequest` with all mandatory validations (currently only CSV import exists).
- [ ] `POST /trips/{id}/dispatch` — explicit `Draft → Dispatched` transition with status updates.
- [ ] `GET /trips/{id}` — fetch one trip.
- [ ] `PUT /trips/{id}` — update a draft trip.
- [ ] `DELETE /trips/{id}` — delete a draft trip.
- [ ] `GET /trips/recent` (see dashboard).
- [ ] Align complete/cancel methods with the frontend: either change backend `PUT` → `PATCH`, or change frontend to `PUT` for `/trips/{id}/complete` and `/trips/{id}/cancel`.

### 1.6 Maintenance

- [ ] `GET /maintenance` — list service records with `search` filter.
- [ ] `POST /maintenance` — create a service record; must set vehicle to `In Shop`.
- [ ] `GET /maintenance/{id}` — fetch one record.
- [ ] `PUT /maintenance/{id}` — update a record.
- [ ] `DELETE /maintenance/{id}` — delete a record.
- [ ] `PATCH /maintenance/{id}/close` — close a record; restore vehicle to `Available` unless `Retired`.
- [ ] `GET /maintenance/service-types` — backend-defined service type options.

### 1.7 Fuel logs

- [ ] `GET /fuel-logs` — list fuel logs with `search`, `sort_by`, `sort_order`.
- [ ] `POST /fuel-logs` — record `{ vehicleId, date, liters, cost }`.
- [ ] `GET /fuel-logs/{id}`, `PUT /fuel-logs/{id}`, `DELETE /fuel-logs/{id}`.

### 1.8 Expenses

- [ ] `GET /expenses` — list expenses with `search`, `sort_by`, `sort_order`.
- [ ] `POST /expenses` — record toll/other/maintenance-linked expenses.
- [ ] `GET /expenses/{id}`, `PUT /expenses/{id}`, `DELETE /expenses/{id}`.
- [ ] `GET /expenses/summary` — return `{ totalOperationalCost }` computed as Fuel + Maintenance only (not hardcoded in the frontend).

### 1.9 Analytics & reports

- [ ] `GET /analytics/kpis` — fuel efficiency (km/l), fleet utilization %, operational cost, vehicle ROI %.
- [ ] `GET /analytics/monthly-revenue` — array of `{ month, revenue }`.
- [ ] `GET /analytics/top-costliest-vehicles` — array of `{ vehicleName, cost }`.
- [ ] `GET /vehicles/{id}/costs` — per-vehicle fuel + maintenance breakdown.
- [ ] `GET /reports/export?format=csv` — server-side CSV export (frontend currently builds CSV from data it never receives).
- [ ] Revenue field on trips/vehicles so ROI = `(Revenue - (Maintenance + Fuel)) / Acquisition Cost` can actually be computed.

### 1.10 Settings & RBAC

- [ ] `GET /settings` — depot name, currency, distance unit.
- [ ] `PATCH /settings` — save general settings.
- [ ] `GET /settings/rbac-matrix` — roles × modules permission matrix; must be the single source of truth for frontend navigation/actions.
- [ ] `PATCH /settings/rbac-matrix` — update permissions if editing is allowed.

---

## 2. Unfulfilled functional requirements

### 3.1 Authentication

- [ ] Enforce RBAC per endpoint (current rules only allow `DISPATCHER` on most GET routes and block other roles).
- [ ] Ensure only authenticated users can reach every non-auth endpoint, including vehicles, maintenance, fuel, expenses, analytics, and settings.
- [ ] Make token/session handling consistent (issue, validate, refresh, logout).

### 3.2 Dashboard

- [ ] Return all 7 KPIs from one endpoint (current response has available vehicles, drivers on duty, and a derived active count only).
- [ ] Support vehicle type / status / region filters end-to-end.
- [ ] Add `region` to the vehicle model so region filtering is possible.

### 3.3 Vehicle registry

- [ ] Full CRUD (create/read/update/delete) via REST, not just CSV import and status lookup.
- [ ] Enforce unique registration number on create/update with a clear `409 Conflict` (DB unique constraint exists, service does not pre-check).
- [ ] Apply the same validation rules to CSV imports.

### 3.4 Driver management

- [ ] Full CRUD via REST.
- [ ] Use `LicenseCategory` enum instead of a free-form `String` category.
- [ ] Validate safety score range including non-negative values (currently only `@Max(100)`).
- [ ] Reject drivers with expired licenses at assignment time, not only at creation time.

### 3.5 Trip management

- [ ] Create trips with source, destination, available vehicle, available driver, cargo weight, planned distance.
- [ ] Enforce the lifecycle `Draft → Dispatched → Completed → Cancelled` and reject invalid transitions.
- [ ] Store final odometer and fuel consumed on completion (workflow Step 6 is impossible with the current `Trip` entity).
- [ ] Recompute vehicle odometer when a trip is completed.

### 3.6 Maintenance

- [ ] Whole module: entity, repository, DTOs, service, controller.
- [ ] Creating an active record switches the vehicle to `In Shop`.
- [ ] Closing a record restores the vehicle to `Available` unless it is `Retired`.
- [ ] In-shop vehicles must disappear from the dispatch pool.

### 3.7 Fuel & expense management

- [ ] Whole module: fuel logs and other expenses (toll, misc, maintenance-linked).
- [ ] Automatically compute total operational cost (Fuel + Maintenance) per vehicle and fleet-wide.

### 3.8 Reports & analytics

- [ ] Compute fuel efficiency from distance and fuel logged.
- [ ] Compute fleet utilization from vehicle/trip state.
- [ ] Compute operational cost from fuel + maintenance.
- [ ] Compute vehicle ROI from revenue, costs, and acquisition cost.
- [ ] Provide CSV export on the backend.

---

## 3. Mandatory business rules

- [ ] Registration number uniqueness enforced on every write path (REST + CSV).
- [ ] Retired or In Shop vehicles can never be dispatched — reject server-side.
- [ ] Drivers with expired licenses cannot be assigned.
- [ ] Suspended drivers cannot be assigned.
- [ ] A vehicle already `On Trip` cannot be assigned again.
- [ ] A driver already `On Trip` cannot be assigned again.
- [ ] Cargo weight must not exceed `maxLoad` — reject server-side.
- [ ] Dispatching sets both vehicle and driver to `On Trip`.
- [ ] Completing a trip sets both vehicle and driver back to `Available`.
- [ ] Cancelling a dispatched trip restores both to `Available`.
- [ ] Creating an active maintenance record sets the vehicle to `In Shop`.
- [ ] Closing maintenance restores the vehicle to `Available`, except when `Retired`.
- [ ] All multi-entity transitions run in a single transaction with locking so concurrent dispatches cannot double-book a vehicle/driver.

---

## 4. Database entities & schema

- [ ] Add `MaintenanceLogs` entity/table.
- [ ] Add `FuelLogs` entity/table.
- [ ] Add `Expenses` entity/table.
- [ ] Add a `Roles` entity/table (currently roles are only an enum on `Users`).
- [ ] Add `region` to `vehicles`.
- [ ] Add final odometer, fuel consumed, revenue, dispatched/completed timestamps to `trips`.
- [ ] Add a DB-level unique constraint on `users.email`.
- [ ] Fix numeric columns: use `BigDecimal` with proper scale for odometer, costs, liters, and weights instead of `float` with `@Column(precision = 2)`.
- [ ] Add schema migrations / seed data so the app runs without manual database setup.

---

## 5. Backend non-functional tasks

- [ ] Configure CORS for the Next.js frontend origin.
- [ ] Load the JWT signing key from configuration/env instead of generating a random key at startup.
- [ ] Add API docs (OpenAPI/Swagger) for the endpoints above.
- [ ] Add unit tests for every mandatory business rule.
- [ ] Add integration tests for the full workflow in section 5 of the spec (register vehicle/driver → dispatch → complete → maintenance → reports).
- [ ] Replace `@Column(precision = 2)` on floats with correct decimal mapping.
- [ ] Ensure error responses are consistent (`400` validation, `401` unauthenticated, `403` forbidden, `404` not found, `409` conflict/business rule).

---

## 6. Bonus features (backend side)

- [ ] Email reminders for expiring licenses.
- [ ] Vehicle document management endpoints (upload/list/delete).
- [ ] Server-side PDF export (CSV is mandatory; PDF is optional).
- [ ] Backend-driven search endpoint used by the global top bar (`GET /search?q=`).

---

## 7. Errors / bugs in current backend code

- [ ] `enums/TripLifecycle.java` — `ACTIVE` and `PENDING` were added to satisfy the repository query, but they are not part of the required lifecycle. Remove them and fix the query to use `DRAFT`/`DISPATCHED`.
- [ ] `repos/TripRepository.java:12` — `findByActiveAndPending()` queries the non-spec statuses, so dashboard active/pending counts are wrong even though the query now parses.
- [ ] `security/SecurityConfig.java:40-45` — `GET /dashboard/**`, `/drivers/**`, `/trips/**` require `DISPATCHER`, blocking Fleet Manager, Safety Officer, and Financial Analyst from their own screens; `.requestMatchers("")` is a placeholder and must be replaced with real financial/analytics rules.
- [ ] `security/SecurityConfig.java` — no CORS configuration; browser calls from the frontend fail preflight.
- [ ] `security/SecurityConfig.java` — HTTP Basic is enabled alongside JWT; should be disabled for a token-only API.
- [ ] `service/JWTService.java:29-38` — the HMAC key is randomly generated on every startup, invalidating all tokens after a restart.
- [ ] `service/JWTService.java` — refresh token is issued but never validated or rotated; no refresh endpoint exists.
- [ ] `controller/AuthController.java:37-47` — login returns `201 Created`; register accepts a client-supplied role, allowing privilege escalation.
- [ ] `service/TripService.java:42-79` — no validation of vehicle status, driver status/expiry, or cargo vs capacity; `request.lifecycle()` lets a client create a trip in any state.
- [ ] `service/TripService.java:58-84` — `findEntity()` returns `null` instead of throwing `ResourceNotFoundException`, causing NPE/500 on missing ids; `updateStatus()` allows any lifecycle transition.
- [ ] `controller/TripController.java:36-50` — uses `PUT` for complete/cancel while the frontend uses `PATCH`.
- [ ] `entity/Vehicle.java:25-28` — `@Column(precision = 2)` on `float` odometer and acquisition cost produces unusable precision; use `BigDecimal(12,2)`.
- [ ] `repos/DriverRepository.java:15` — `Optional<List<DriverResponse>> findFirstByStatus(...)` has an invalid return shape; `DriverResponse.categories` does not map to `Driver.category`.
- [ ] `exception/GlobalExceptionHandler.java:48-51` — catches every `Exception` and returns 500, hiding 4xx errors; `IllegalArgumentException` is always mapped to 401.
- [ ] `service/UserService.java:28-34` — email uniqueness checked in application code only (race condition); add DB constraint.
- [ ] `utils/CsvParser.java` + all `*Service.createFromCsv()` — CSV imports persist raw entities without bean validation or business rule checks.
- [ ] Multiple services — no `@Transactional` boundary around operations that update a trip plus a vehicle plus a driver; concurrent dispatch can double-book resources.
- [ ] `dto/DashboardResponse.java` — exposes `Trip` entities directly and lacks most required KPI fields.
- [ ] `src/test/.../TransitOpsApplicationTests.java` — only a context-load test exists; no business rule coverage.
