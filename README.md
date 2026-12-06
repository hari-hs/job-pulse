# JobPulse

[![CI](https://github.com/hari-hs/job-pulse/actions/workflows/ci.yml/badge.svg)](https://github.com/hari-hs/job-pulse/actions/workflows/ci.yml)

**A full-stack job application tracker built with Java, Spring Boot, React, and PostgreSQL.**

JobPulse helps candidates organize applications, track progress, review status history, and schedule follow-up reminders from one dashboard.

## Screenshots

Screenshots will be stored in `docs/screenshots/`. Add the images using the filenames below, then uncomment the corresponding image lines.

| Dashboard | Applications |
| --- | --- |
| <!-- ![JobPulse dashboard](docs/screenshots/dashboard.png) --> **Add:** `docs/screenshots/dashboard.png` | <!-- ![Applications list](docs/screenshots/applications.png) --> **Add:** `docs/screenshots/applications.png` |

| Reminder workflow |
| --- |
| <!-- ![Reminder workflow](docs/screenshots/reminders.png) --> **Add:** `docs/screenshots/reminders.png` |

## What it does

- **Application management** — create, update, search, filter, sort, and paginate job applications.
- **Progress tracking** — record status changes with a persistent application history.
- **Dashboard analytics** — view application totals, status distribution, response rate, and a rolling 12-week trend.
- **Follow-up reminders** — schedule email reminders with bounded retries and recovery of abandoned processing work.
- **Secure accounts** — JWT authentication, BCrypt password hashing, and user-scoped data access.

## Tech stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 4, Spring Security, Spring Data JPA |
| Frontend | React 19, Vite |
| Database | PostgreSQL, Flyway |
| Authentication | JWT, BCrypt |
| Email | SMTP (MailHog for local development) |
| Infrastructure | Docker Compose, Nginx |
| CI | GitHub Actions |

## Run locally

**Prerequisite:** Docker Desktop or Docker Engine with the Compose plugin.

Clone the repository and start the complete stack:

```bash
git clone https://github.com/hari-hs/job-pulse.git
cd job-pulse
docker compose up --build
```

Open the services:

| Service | URL |
| --- | --- |
| JobPulse | http://localhost:5173 |
| MailHog inbox | http://localhost:8025 |
| Backend health | http://localhost:8080/actuator/health |

MailHog captures outgoing email locally; it does not deliver messages to real inboxes. Stop the stack with `docker compose down`. Add `-v` only if you intend to delete the local PostgreSQL data volume.

The Compose configuration is for local development. Set your own database credentials and JWT secret through environment variables or a local `.env` file before using a non-local environment. Never expose development defaults publicly.

## API overview

All routes are under `/api`. Registration and login are public; other endpoints require `Authorization: Bearer <token>`.

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | `/auth/register`, `/auth/login` | Create an account or authenticate |
| GET | `/users/me` | Current account |
| GET, POST | `/applications` | List applications or create one |
| GET, PUT, PATCH, DELETE | `/applications/{id}` | Read, update, change status, or delete |
| GET | `/applications/{id}/history` | View status history |
| GET, POST | `/applications/{id}/reminders` | List or schedule reminders |
| DELETE | `/reminders/{id}` | Delete a reminder |
| GET | `/dashboard/summary` | Dashboard metrics |

The applications endpoint supports pagination, sorting, status/company/date filters, and case-insensitive search across company, job title, and notes.

## Run tests

Backend tests (PostgreSQL must be available at the configured address):

```bash
cd backend
./mvnw test
```

On Windows PowerShell, use `./mvnw.cmd test`.

Frontend production build:

```bash
cd frontend
npm ci
npm run build
```

GitHub Actions runs backend tests, the frontend build, and Docker image builds on pushes and pull requests to `main`.

## Design notes

Reminder processing uses bounded retry attempts and a processing lease so abandoned work can be reclaimed. SMTP delivery and the database status update cannot be committed atomically; if a mail server accepts a message but the process stops before recording success, a retry may send a duplicate.

This repository includes a local development stack, not a production deployment. A production environment still needs managed secrets, database provisioning, TLS, backups, monitoring, and production SMTP configuration.

---

Built as a portfolio project to demonstrate full-stack application development, API design, authentication, relational data modelling, background processing, testing, and containerized development.
