# CLAUDE.md

Shared instructions for AI assistants on this repo. `docs/DESIGN.md` is the source of truth;
if this file and DESIGN.md disagree, or DESIGN.md looks wrong or ambiguous, stop and ask.

## Project

Portfolio Tracker: Spring Boot REST API + React frontend for managing stock portfolios and
valuing them. A learning project for a Java/Spring interview, so the developer's
understanding matters as much as the code.

## Stack

- Java 21, Spring Boot 4.2 (Spring Framework 7), Maven via `./mvnw`
- Spring Web MVC, Spring Data JPA (Hibernate 7), Jakarta Bean Validation, Flyway
- PostgreSQL 16 in Docker Compose (local only); Jackson 3 (`tools.jackson.*`)
- Tests: JUnit 5, Mockito, AssertJ, Spring Boot Test, Testcontainers 2
- Quality: Spotless (google-java-format), JaCoCo; springdoc-openapi 3.x
- Frontend: React + TypeScript (Vite), TanStack Query, React Router

## Layout

```
backend/src/main/java/io/github/chaseelander/portfolio/
  config/  domain/  repository/  service/  web/  exception/
backend/src/main/resources/db/migration/   # V<n>__snake_case.sql
backend/src/test/java/.../{service,web,repository,integration}/
frontend/src/{api,components,pages}/
```

Calls flow controller -> service -> repository only. Entities never leave the service layer.

## Commands

```
docker compose up -d                       # start PostgreSQL (needs .env from .env.example)
cd backend && ./mvnw spring-boot:run       # run the API on :8080
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # static prices, SQL logs
cd backend && ./mvnw test                  # unit + slice tests (*Test)
cd backend && ./mvnw verify                # full gate: format, *IT tests, coverage
cd frontend && npm run dev                 # Vite on :5173, proxies /api to :8080
```

## Coding standards (DESIGN.md §7)

- Google Java Style, enforced by Spotless. No Lombok.
- Constructor injection with `final` fields; never field `@Autowired`.
- DTOs are records; map entities to DTOs in static mappers in `web`.
- Classes package-private unless another package needs them.
- Money and quantities are `BigDecimal` (from strings), compared with `compareTo`; round
  with `HALF_EVEN` only at presentation; serialize as JSON strings.
- `@Transactional(readOnly = true)` on reads, `@Transactional` on writes; never on controllers.
- Public methods never return `null`; use `Optional` or throw a domain exception.
- Every error is RFC 9457 `ProblemDetail` from one `@RestControllerAdvice`.
- Schema changes only via Flyway; `ddl-auto: validate`.
- SLF4J parameterized logging. Cognitive complexity under 15 per method.

## Secure coding

- Bound parameters only (Spring Data / `@Query`); never concatenate SQL.
- Validate every request DTO; size limits on every string.
- 500 responses never include stack traces or exception messages; log server-side.
- Never log emails or personal data; don't expose entity internals.
- Secrets only from environment variables; never commit `.env` or credentials.
- Map request DTOs to entities field by field (no mass assignment).

## Testing (DESIGN.md §8)

- PostgreSQL via Testcontainers with `@ServiceConnection`. **Never H2.**
- Unit tests (`*Test`, Surefire) need no Spring; integration tests are `*IT` (Failsafe).
- Slices: `@WebMvcTest` + `@MockitoBean`, `@DataJpaTest` + Testcontainers.
- Names: `should<Outcome>When<Condition>`; Arrange / Act / Assert.
- `BigDecimal` assertions use `isEqualByComparingTo`.
- Tests set up their own data and never depend on order.
- Service-layer line coverage at least 80%.

## How we work

1. **Small chunks:** one logical change, under ~150 changed lines (generated files exempt,
   but committed separately).
2. **Checkpoint every chunk:** say what and why (cite the DESIGN.md section), make the
   change, run the relevant check and show the result, explain the concept plus one
   interview point, show `git status` and diff summary, propose a commit message, then
   **stop**. Commit only when the developer replies "commit".
3. **Commits:** Conventional Commits, `type(scope): imperative summary`, lowercase, under 72
   chars, no period; short "why" body when not obvious. Types: feat, fix, test, refactor,
   docs, build, chore.
4. **Branches and PRs:** one branch per phase (`feature/phase-N-name`). Push after every
   commit. After the phase's first commit, open a **draft** PR to `main` with
   `gh pr create --draft`. At phase end run `./mvnw verify`, add evidence for each acceptance
   criterion to the PR, and mark it ready (`gh pr ready`). The developer merges; then switch
   to `main` and pull.
5. **Scope:** current phase only.
6. **Teaching mode:** before core learning pieces (Phase 1 bean exercises, entities and
   repositories, exception handler, valuation service), ask whether the developer writes it
   with hints or Claude drafts and walks through it. Review developer code like a senior
   engineer against these standards.
7. **Safety:** never force-push or rewrite pushed history; ask before destructive commands,
   including deleting Docker volumes.
