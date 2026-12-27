# Mini Support Ticket Tracker

A lightweight support operations dashboard for creating, triaging, monitoring, updating, and deleting support tickets. Ticket records are persisted in MySQL and served by a layered Spring Boot REST API. The React dashboard reads live data from that API; it does not use mock or in-memory ticket data.

## Problem statement

Small support teams need a shared place to track requests, understand their urgency, and keep an eye on tickets that have been left open too long. This project provides that focused workflow without introducing authentication, service orchestration, or other infrastructure outside the scope of a small team tool.

## Objectives

- Persist tickets reliably in MySQL.
- Validate create and status-update requests at the API boundary.
- Expose a simple REST API with useful HTTP status codes and consistent errors.
- Provide a responsive dashboard with live counts, filtering, details, and status changes.
- Surface high-priority and aging tickets through Ticket Pulse.

## Technology stack

| Area | Technologies |
|---|---|
| Backend | Java 17, Spring Boot 3.3.5, Spring Web, Spring Data JPA, Hibernate, Jakarta Validation, Maven |
| Database | MySQL 8+ |
| Frontend | React 18, Vite 6.4.6, JavaScript, Axios, CSS |
| Tests | JUnit 5, Spring MVC Test, Mockito |

## System architecture

```mermaid
flowchart LR
    Browser[React + Vite dashboard] -->|Axios / JSON| API[Spring MVC REST API]
    API --> Controller[Ticket controller]
    Controller --> Service[Ticket service]
    Service --> Repository[Spring Data JPA repository]
    Repository --> Hibernate[Hibernate ORM]
    Hibernate --> DB[(MySQL: support_ticket_tracker)]
    API -. CORS allowlist .-> Browser
```

### Request lifecycle

```mermaid
sequenceDiagram
    actor User
    participant UI as React dashboard
    participant API as Spring controller
    participant Service as Ticket service
    participant Repo as JPA repository
    participant DB as MySQL
    User->>UI: Submit or update a ticket
    UI->>API: JSON request (Axios)
    API->>API: Bean Validation and enum parsing
    API->>Service: Validated DTO
    Service->>Repo: Create, query, update, or delete
    Repo->>DB: SQL via Hibernate
    DB-->>Repo: Persisted ticket
    Repo-->>Service: Entity
    Service-->>API: Response DTO
    API-->>UI: JSON + HTTP status
    UI->>API: Refresh the ticket list
```

## Project layout

```text
backend/
  src/main/java/com/tickettracker/
    config/       # Restricted CORS configuration
    controller/   # HTTP endpoints
    dto/          # Request, response, and error models
    entity/       # Ticket entity and enums
    exception/    # Not-found exception and global API error mapping
    repository/   # Spring Data JPA queries
    service/      # Transactional business operations
  src/main/resources/
    db/schema.sql # MySQL table, constraints, and indexes
    application.properties
  src/test/java/  # Controller/API behavior tests
frontend/
  src/api/        # Axios API functions
  src/App.jsx     # Dashboard, form, list, filters, details, Ticket Pulse
  src/styles.css  # Responsive dashboard styling
```

## Database schema

The application uses a single normalized `tickets` table: every row stores one ticket and its attributes; no derived dashboard counts, age, or overdue flag are persisted. `backend/src/main/resources/db/schema.sql` creates the table and constraints at startup; Hibernate uses `spring.jpa.hibernate.ddl-auto=validate` to check the entity mapping against the schema.

| Column | Type | Constraints |
|---|---|---|
| `id` | BIGINT | Primary key, auto-increment |
| `title` | VARCHAR(150) | Not null |
| `description` | TEXT | Not null |
| `priority` | VARCHAR(20) | Not null; `LOW`, `MEDIUM`, or `HIGH` |
| `status` | VARCHAR(20) | Not null; `OPEN`, `IN_PROGRESS`, or `RESOLVED` |
| `version` | BIGINT | Not null, default `0`; JPA optimistic lock version |
| `created_at` | TIMESTAMP | Not null, set on insert |
| `updated_at` | TIMESTAMP | Not null, set on insert and update |

Database CHECK constraints reject unsupported priority and status values even if a write bypasses API validation. The `created_at` index supports newest-first list ordering; the composite `(status, created_at)` index supports status-filtered newest-first lists. One table is sufficient for the current workflow and avoids needless joins/tables.

## REST API

Base URL: `http://localhost:8080/api`

| Method | Path | Purpose | Success |
|---|---|---|---|
| `POST` | `/tickets` | Create a ticket (new tickets start `OPEN`) | `201 Created` |
| `GET` | `/tickets` | List tickets, newest first | `200 OK` |
| `GET` | `/tickets?status=OPEN` | Filter by `OPEN`, `IN_PROGRESS`, or `RESOLVED` | `200 OK` |
| `GET` | `/tickets/stats` | Aggregated dashboard counts | `200 OK` |
| `GET` | `/tickets/{id}` | Get complete ticket details | `200 OK` |
| `PATCH` | `/tickets/{id}` | Update ticket status using its current version | `200 OK`; `409 Conflict` for a stale version |
| `DELETE` | `/tickets/{id}` | Delete a ticket (bonus feature) | `204 No Content` |

Swagger UI is available at <http://localhost:8080/swagger-ui/index.html> and the OpenAPI document at <http://localhost:8080/v3/api-docs> when the backend starts.

Create request:

```json
{
  "title": "Cannot access shared drive",
  "description": "The Finance share returns an access denied message.",
  "priority": "HIGH"
}
```

Create/get response:

```json
{
  "id": 1,
  "title": "Cannot access shared drive",
  "description": "The Finance share returns an access denied message.",
  "priority": "HIGH",
  "status": "OPEN",
  "version": 0,
  "createdAt": "2026-12-28T00:00:00Z",
  "updatedAt": "2026-12-28T00:00:00Z"
}
```

Status update:

```json
{ "status": "IN_PROGRESS", "version": 0 }
```

The response contains the incremented `version`. The dashboard submits that version with each status change. A stale version returns HTTP 409 with a message asking the client to refresh; the UI refreshes after successful updates.

Dashboard statistics response:

```json
{
  "total": 12,
  "open": 5,
  "inProgress": 3,
  "resolved": 4,
  "highPriority": 2
}
```

Errors use a consistent shape, with no stack trace or internal exception details:

```json
{
  "timestamp": "2026-12-28T00:00:00Z",
  "status": 404,
  "message": "Ticket with id 999 was not found",
  "path": "/api/tickets/999"
}
```

## Setup and run

### 1. MySQL

Install/start MySQL 8+ and create the application database and a least-privilege local user. For example, run as a MySQL administrator (replace the sample password locally; do not commit it):

```sql
CREATE DATABASE support_ticket_tracker CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'ticket_app'@'localhost' IDENTIFIED BY 'choose-a-local-password';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX ON support_ticket_tracker.* TO 'ticket_app'@'localhost';
FLUSH PRIVILEGES;
```

Then run the application with the credentials below. Spring executes `db/schema.sql` at startup, and Hibernate validates the entity against the created table. The account needs `CREATE` privilege for the idempotent schema initialization script; database creation is done separately by the administrator. The default JDBC URL includes `createDatabaseIfNotExist=true` for local convenience; remove that option if the DB user should not create databases.

### 2. Backend

From `backend/`, set connection values in the current shell or your local environment. Never commit a real `.env` file or password.

PowerShell example:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/support_ticket_tracker?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME = "ticket_app"
$env:DB_PASSWORD = "choose-a-local-password"
$env:FRONTEND_ORIGIN = "http://localhost:5173"
mvn spring-boot:run
```

Alternatively use `backend/.env.example` as a reference for environment variable names; Spring Boot does not load `.env` files by default. To build/package: `mvn clean package`; run the jar with `java -jar target/support-ticket-tracker-1.0.0.jar`.

### 3. Frontend

From `frontend/`:

```powershell
npm install
npm run dev
```

Optional: set `VITE_API_URL` (for example `http://localhost:8080/api`) before starting Vite. Its default is that URL. For a production bundle run `npm run build`; preview it with `npm run preview`.

### Application URLs

- Dashboard: <http://localhost:5173>
- API: <http://localhost:8080/api/tickets>

## Validation and error handling

- Title and description are required and non-blank; title is limited to 150 characters.
- Priority and status are represented by Java enums, so unsupported values are rejected with HTTP 400.
- Unknown ticket IDs return HTTP 404.
- A missing status or version, malformed JSON, and invalid enum values return HTTP 400.
- Status updates compare the submitted version and use JPA `@Version`. A concurrent write that wins after the version check is caught by the database update's version predicate; its losing transaction receives HTTP 409 rather than overwriting the winner.
- Global exception handling returns timestamp, HTTP status, message, and request path.
- Unexpected server and database failures return a safe generic message without stack traces to clients. Failures are written to backend logs as `ADMIN ALERT` entries. The browser presents an actionable system alert and asks the operator to notify the administrator when an API request fails. An email/chat notification channel is not configured in this standalone application.

## Security considerations

- There is no authentication or authorization, as explicitly scoped. Do not expose this service publicly or use it for sensitive support data without adding an access-control layer.
- Database credentials are read from environment variables, not source-controlled properties.
- CORS allows the configured `FRONTEND_ORIGIN` only (default `http://localhost:5173`).
- Request DTOs and Bean Validation constrain API inputs; status filters and values use enums.
- Database CHECK constraints independently restrict stored enum strings.
- Avoid granting the application's database user broad server-wide privileges.

## Ticket Pulse

Ticket Pulse combines dashboard counts from `/tickets/stats` with ticket timestamps returned by the API:

- Total, open, in-progress, resolved, and HIGH-priority counts are computed by one grouped SQL aggregation (`GROUP BY status, priority`).
- Count and per-ticket warning for open tickets older than 24 hours.
- A follow-up warning for any non-resolved ticket at least 48 hours old.
- Ticket age is calculated dynamically in the browser from `createdAt` (refreshed every minute); no age or overdue flag is saved.
- Each row explains its urgency, for example “HIGH priority, open for 30 hours”; details identify resolved tickets and overdue open work.
- The ticket list can filter by status and priority together; these filters operate on the full ticket list returned by the API.

There are no extra tables, scheduled jobs, or additional backend services for this feature.

## Testing

Run backend tests from `backend/`:

```powershell
mvn test
```

Run the frontend production compilation from `frontend/`:

```powershell
npm run build
```

Verification completed in this workspace: `mvn clean test` passed all 13 tests; `npm run build` succeeded; `npm audit` reported zero vulnerabilities. The live MySQL persistence/API smoke test has not been run here: the local MySQL service rejected passwordless `root` access, and no database credentials are configured in this environment. Configure `DB_USERNAME` and `DB_PASSWORD` as described above, then run the manual persistence smoke test below.

Focused tests cover creation defaulting to OPEN, blank title and description validation, invalid priority/status enums, status filtering, missing-ticket 404s, successful status updates, required update versions, and stale-version HTTP 409 handling. Service tests verify the default status and reject stale versions before saving. For a live database persistence test, start the backend and use the following PowerShell commands:

```powershell
$created = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/tickets -ContentType "application/json" -Body '{"title":"Smoke test","description":"Verify MySQL persistence","priority":"HIGH"}'
$created
Invoke-RestMethod http://localhost:8080/api/tickets
Invoke-RestMethod "http://localhost:8080/api/tickets?status=OPEN"
Invoke-RestMethod -Method Patch -Uri "http://localhost:8080/api/tickets/$($created.id)" -ContentType "application/json" -Body ('{"status":"IN_PROGRESS","version":' + $created.version + '}')
Invoke-RestMethod http://localhost:8080/api/tickets/$($created.id)
Invoke-RestMethod http://localhost:8080/api/tickets/stats
```

Run the final GET again after restarting the backend to confirm the record remains in MySQL. Remove the smoke-test ticket via `Invoke-RestMethod -Method Delete -Uri "http://localhost:8080/api/tickets/$($created.id)"` if desired.

## Architectural decisions and assumptions

- The service layer owns ticket operations and transaction boundaries; controllers only map HTTP to service calls.
- API DTOs keep persistence entities out of the public request contract.
- DTOs are Java records where practical, with Bean Validation on incoming payloads.
- MySQL is the source of truth; no mock ticket data or in-memory persistence is used.
- Status updates use `PATCH` because only status is mutable through this API. A required `version` field and JPA optimistic locking prevent lost updates without locking rows for the duration of a user's editing time.
- Service-layer transactions group each write into one unit of work; read methods use read-only transactions.
- The dashboard requests one statistics response; the repository calculates status/priority totals with a single grouped query.
- Schema creation is explicit SQL and Hibernate validates it, avoiding accidental schema mutation at application startup. Production schema evolution should use versioned migrations such as Flyway.

## Limitations and future improvements

- Authentication, roles, and per-team access controls are intentionally absent.
- Administrator alerts are backend log events and browser messages, not external email/SMS delivery.
- Pagination/search and an audit history are not included.
- Role-based authentication/authorization is a future enhancement, not implemented.
- Status history is intentionally not implemented.
- Production deployment should add database migrations, TLS, managed secrets, observability/alert routing, and deployment-specific CORS settings.
