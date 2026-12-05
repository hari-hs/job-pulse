# JobPulse

[![CI](https://github.com/hari-hs/job-pulse/actions/workflows/ci.yml/badge.svg)](https://github.com/hari-hs/job-pulse/actions/workflows/ci.yml)

JobPulse is a full-stack job application tracker. It includes account registration and login, application tracking, status history, reminders delivered by email, and a dashboard with application statistics.

## Features

- JWT-based registration and login with BCrypt password hashes.
- Per-user application create, list, search, filter, sort, update, and delete.
- Append-only status history; status changes can include a note.
- Per-application reminders with bounded send retries and recovery of abandoned processing claims.
- Dashboard totals, status breakdown, response rate, and a rolling 12-week trend.
- Pagination for application lists.

## Architecture and stack

- `backend/`: Java 21, Spring Boot 4, Spring Security, Spring Data JPA, Flyway, PostgreSQL, and SMTP email.
- `frontend/`: React 19 and Vite. The frontend uses a shared Axios client and relative `/api` URLs.
- `docker-compose.yml`: local PostgreSQL, Mailhog, backend, and nginx-served frontend.
- `.github/workflows/ci.yml`: backend tests, frontend build, and Docker image builds on pushes and pull requests to `main`.

The API owns validation, authentication, user ownership checks, persistence, and reminder scheduling. PostgreSQL schema changes are versioned in `backend/src/main/resources/db/migration/`.

## Prerequisites

For the full Docker setup, install Docker Engine or Docker Desktop with the Compose plugin.

For native development, install Java 21, Maven (or use the Maven wrapper), Node.js 22 with npm, and Docker for PostgreSQL and Mailhog. The native backend defaults to PostgreSQL at `localhost:5433` and SMTP at `localhost:1025`.

## Run the local stack with Docker

```sh
docker compose up --build
```

Open the app at <http://localhost:5173>, Mailhog at <http://localhost:8025>, and the backend health endpoint at <http://localhost:8080/actuator/health>.

Stop the stack with `docker compose down`. Add `-v` only when you intend to remove the local PostgreSQL data volume.

The Compose defaults are for local development only. Override `DB_NAME`, `DB_USER`, `DB_PASSWORD`, and `JWT_SECRET` through the shell environment or a local `.env` file when needed. Do not expose the development stack or its default credentials to a public network.

## Run services natively

Start only the infrastructure:

```sh
docker compose up -d postgres mailhog
```

In another terminal, start the backend:

```sh
cd backend
./mvnw spring-boot:run
```

On Windows PowerShell use `./mvnw.cmd spring-boot:run` or `mvn spring-boot:run`.

In a third terminal, install and start the frontend:

```sh
cd frontend
npm ci
npm run dev
```

Vite proxies `/api` to `localhost:8080`. The production frontend nginx configuration uses the same relative API paths and proxies them to the backend container.

## Configuration

The default Spring profile is for local development and supplies local-only PostgreSQL, Mailhog, and JWT defaults. `application-prod.yml` has no database, SMTP, or JWT secret fallbacks. To activate it, set `SPRING_PROFILES_ACTIVE=prod` and provide all required values in the deployment environment.

| Variable | Default in local profile | Purpose |
| --- | --- | --- |
| `DB_HOST` | `localhost` | PostgreSQL hostname |
| `DB_PORT` | `5433` | PostgreSQL port |
| `DB_NAME` | `jobpulse` | Database name |
| `DB_USER` | `jobpulse` | Database username |
| `DB_PASSWORD` | `jobpulse` | Local development database password |
| `JWT_SECRET` | local development key | HMAC signing key; production must supply a secret of at least 32 bytes |
| `JWT_EXPIRATION_MS` | `86400000` | JWT lifetime in milliseconds |
| `MAIL_HOST` | `localhost` | SMTP host (Mailhog locally) |
| `MAIL_PORT` | `1025` | SMTP port |
| `MAIL_FROM` | `noreply@jobpulse.local` | Sender address |
| `REMINDER_SCHEDULER_FIXED_DELAY_MS` | `300000` | Scheduler interval |
| `REMINDER_PROCESSING_TIMEOUT_MS` | `900000` | Lease duration before abandoned reminder work can be reclaimed |
| `REMINDER_MAX_ATTEMPTS` | `3` | Maximum delivery claims before a reminder is marked failed |

Health endpoint details are hidden. The API is same-origin in the supported Vite and nginx setups, so no permissive CORS policy is enabled.

## API overview

All API routes are under `/api`. Except registration and login, requests require `Authorization: Bearer <token>`.

| Method | Route | Purpose |
| --- | --- | --- |
| `POST` | `/auth/register` | Register and receive a JWT |
| `POST` | `/auth/login` | Authenticate and receive a JWT |
| `GET` | `/users/me` | Current account |
| `GET` | `/applications` | Paginated list; supports `status`, `company`, `q`, `dateFrom`, `dateTo`, `page`, `size`, and Spring `sort` parameters |
| `POST` | `/applications` | Create an application |
| `GET` | `/applications/{id}` | Read an owned application |
| `PUT` | `/applications/{id}` | Update application fields |
| `PATCH` | `/applications/{id}/status` | Change status and record history |
| `GET` | `/applications/{id}/history` | Read status history |
| `DELETE` | `/applications/{id}` | Delete an owned application |
| `GET` | `/applications/{id}/reminders` | List reminders for an owned application |
| `POST` | `/applications/{id}/reminders` | Create a reminder with future `remindAt` and optional message |
| `DELETE` | `/reminders/{id}` | Delete an owned reminder |
| `GET` | `/dashboard/summary` | Read dashboard aggregates |

Search `q` is a case-insensitive partial match across company, job title, and notes. The separate `company` filter remains supported. Sort parameters use Spring's format, for example `sort=companyName,asc`.

## Tests and builds

Backend tests (requires PostgreSQL at the configured address):

```sh
cd backend
./mvnw test
```

Frontend dependency installation, audit, and production build:

```sh
cd frontend
npm ci
npm audit
npm run build
```

There is no frontend lint script configured. CI runs the backend test suite, frontend production build, and backend/frontend Docker image builds.

## Operational limitations

The reminder scheduler retries failed delivery up to the configured attempt limit and can reclaim a `PROCESSING` reminder after its lease expires. SMTP delivery and the PostgreSQL status update cannot be committed atomically: if an SMTP server accepts an email and the process stops before recording `SENT`, a later retry can send a duplicate. Configure the lease longer than expected mail-send duration and use a mail provider with idempotency support if duplicate delivery must be reduced further.

The repository provides local development infrastructure, not a production deployment target. Production SMTP credentials, database provisioning, TLS/ingress, backups, monitoring, and secret management must be supplied by the deployment environment.
