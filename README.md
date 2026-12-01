# Portfolio Tracker

A Spring Boot REST API with a React frontend that lets an investor manage portfolios of
stock holdings and see their market value, unrealized gain or loss, and allocation. It is a
learning project built to professional standards: a layered Spring Boot 4 / Java 21 backend
on PostgreSQL with Flyway migrations, exact `BigDecimal` money math, RFC 9457 Problem
Details errors, and tests against real PostgreSQL via Testcontainers.

> Work in progress. See [`docs/DESIGN.md`](docs/DESIGN.md) for the architecture and build plan.

## Run locally

Prerequisites: JDK 21, Docker (Desktop or Engine with Compose v2), and Git. Node LTS is
needed once the frontend lands.

```bash
cp .env.example .env                       # then set POSTGRES_PASSWORD in .env
docker compose up -d --wait                # PostgreSQL 16 on localhost:5432
cd backend && ./mvnw spring-boot:run       # API on http://localhost:8080
```

On Windows without Git Bash, use `copy` instead of `cp` and `mvnw.cmd` instead of `./mvnw`.
The app reads the same `.env` as Docker Compose, so credentials live in one untracked file.

### Tests

```bash
cd backend && ./mvnw test                  # starts a throwaway PostgreSQL via Testcontainers
```

Tests need Docker running but not the Compose database, and no `.env`.

### Stop

```bash
docker compose down                        # stops PostgreSQL; data is kept in a named volume
```

`docker compose down -v` also deletes the volume and all local data.
