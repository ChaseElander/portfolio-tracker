# Portfolio Tracker: Technical Design and Build Plan

Nov 30, 2026

## 1. Overview

The Portfolio Tracker is a Spring Boot REST API with a React frontend that lets an investor manage portfolios of stock holdings and see their market value, gain or loss, and allocation. It is a learning project built to professional standards, scoped to finish in 2 to 3 weeks by someone who knows Java but is new to Spring.

The project is the foundation for a longer series. Later projects add trading, market data, security, batch processing, and messaging on top of it, so v1 is designed to grow without restructuring.

### Goals

- Learn the core of Spring: the IoC container, dependency injection, Spring MVC, Spring Data JPA, validation, and transactions.
- Practice enterprise engineering habits: layered architecture, DTOs, database migrations, standardized errors, and automated tests.
- Produce a portfolio piece on GitHub with a clear README that can be walked through in an interview.
- Understand the computer science behind each decision, not only the annotations.

### Non-goals for v1

- Authentication and authorization (planned for project 4).
- Live market data (planned for project 3; v1 uses stored prices behind an interface).
- Placing trades or moving cash (planned for project 2).
- Containerized deployment, CI/CD, and cloud hosting.
- Audit trails, metrics, and distributed tracing.

## 2. Requirements

The system must let one investor see what their portfolios are worth and how they are allocated, with every number computed exactly and every bad input rejected with a clear message.

### Functional requirements

| ID | Requirement |
| --- | --- |
| FR-1 | Create, view, update, and delete investors (name, email). Email is unique. |
| FR-2 | Create, view, rename, and delete portfolios owned by an investor. Portfolio names are unique per investor. |
| FR-3 | Add, update, and remove holdings in a portfolio: ticker symbol, quantity, and average cost per share. One holding per ticker per portfolio. |
| FR-4 | Maintain a catalog of instruments (ticker, name, asset type, current price). |
| FR-5 | Return a portfolio valuation: market value per holding, total value, total cost basis, unrealized gain or loss in dollars and percent, and allocation percent per holding. |
| FR-6 | List endpoints support pagination and sorting. |
| FR-7 | The React frontend lets a user browse portfolios, view a valuation summary, and add, edit, or remove holdings. |

### Non-functional requirements

| ID | Requirement |
| --- | --- |
| NFR-1 | Money and quantities use `BigDecimal`, never `double`. Money is rounded to 2 decimals with `RoundingMode.HALF_EVEN` (banker's rounding) only at presentation. |
| NFR-2 | All input is validated at the API boundary; invalid requests return HTTP 400 with field-level errors. |
| NFR-3 | Every error uses one JSON format (RFC 9457 Problem Details). |
| NFR-4 | The database schema is created only by versioned Flyway migrations, never by Hibernate auto-DDL. |
| NFR-5 | Service-layer line coverage of at least 80%, with integration tests against real PostgreSQL. |
| NFR-6 | The API is self-documented through OpenAPI and viewable in Swagger UI. |
| NFR-7 | A fresh clone runs locally with Docker, a JDK, and Node, using at most three commands. |
| NFR-8 | Valuation of a portfolio with 100 holdings responds in under 200 ms locally, with no N+1 queries. |

## 3. Technology stack

Every choice favors what large Java shops actually run, so the skills transfer directly to the job. Pin exact versions in `pom.xml` and `package.json` when you start; check the Spring Boot and Node release pages for the current stable lines.

| Layer | Choice | Why |
| --- | --- | --- |
| Language | Java 21 (LTS) | Current long-term support release; records, pattern matching, and virtual threads are worth knowing. |
| Framework | Spring Boot 4.2 (Spring Framework 7) | Auto-configuration and starters; the industry default for Java services. |
| Build | Maven, with the Maven Wrapper (`mvnw`) | More common than Gradle in large enterprises; the wrapper pins the Maven version for everyone. |
| Web | Spring Web MVC | Synchronous, thread-per-request model; simpler to learn than WebFlux and still dominant. |
| Persistence | Spring Data JPA with Hibernate | Repository abstraction over JPA; teaches ORM trade-offs. |
| Database | PostgreSQL 16, run locally in Docker Compose | Production-grade relational database with exact `NUMERIC` types. |
| Migrations | Flyway | Versioned, reviewable SQL schema changes. |
| Validation | Jakarta Bean Validation (Hibernate Validator) | Declarative input rules such as `@NotBlank` and `@Positive`. |
| API docs | springdoc-openapi | Generates an OpenAPI spec and Swagger UI from the code. |
| Boilerplate | Java records for DTOs; no Lombok | Records are built in and keep the code explicit while you learn. |
| Testing | JUnit 5, Mockito, AssertJ, Spring Boot Test, Testcontainers | Unit, slice, and integration tests against real PostgreSQL. |
| Code quality | Spotless (google-java-format), JaCoCo | Consistent formatting and coverage reports. |
| Frontend | React with TypeScript, built by Vite | Fast tooling; TypeScript types mirror the API contract. |
| Frontend data | TanStack Query | Caching, loading, and error states for API calls without hand-rolled state. |
| Frontend routing | React Router | Standard client-side routing. |

Docker is used only to run PostgreSQL on your machine. Deploying the app itself is out of scope for v1.

### Spring Boot 4 notes

The plan was written for Spring Boot 3.x, but start.spring.io no longer offers 3.x and the 3.5 line is out of open-source support, so the project uses 4.2. The concepts in this document are unchanged; a few details differ from most 3.x tutorials:

- **Modular starters.** Features that used to come with a broad starter now have their own, for example `spring-boot-starter-flyway` for Flyway and separate test starters for slices such as `@WebMvcTest` and `@DataJpaTest`. If an annotation or auto-configuration seems missing, check for a dedicated starter first.
- **Jackson 3.** JSON mapping uses Jackson 3, whose packages are `tools.jackson.*` instead of `com.fasterxml.jackson.*`. Annotations such as `@JsonFormat` keep their old package.
- **Matching library lines.** Use the versions managed by the Boot parent (Testcontainers 2.x, Hibernate 7) and springdoc-openapi 3.x, which is the line built for Boot 4.

## 4. Architecture and design principles

The backend is a layered monolith: each request passes down through a controller, a service, and a repository, and dependencies only ever point downward. A monolith is the right call at this size; a clean internal structure keeps the option of splitting into services later.

```mermaid
flowchart TB
  FE["React frontend<br/>Vite, TypeScript, TanStack Query"]
  subgraph APP["Spring Boot application"]
    direction TB
    CTL["Controller layer (web)<br/>Routes, status codes, DTOs, validation"]
    SVC["Service layer (service)<br/>Business rules, valuation math, @Transactional"]
    REPO["Repository layer (repository)<br/>Spring Data JPA, JOIN FETCH queries"]
    ERR["GlobalExceptionHandler<br/>@RestControllerAdvice to Problem Details"]
    PP["PriceProvider interface<br/>v1: DatabasePriceProvider<br/>Later: live market feed"]
    CTL --> SVC --> REPO
    CTL --> ERR
    SVC --> PP
  end
  DB[("PostgreSQL 16<br/>Flyway migrations, Docker Compose")]
  FE -- "HTTP + JSON at /api/v1" --> CTL
  REPO -- "SQL over JDBC" --> DB
```

Arrows show the direction of calls and dependencies. Controllers hand exceptions to the error handler, and the service layer reaches prices only through the `PriceProvider` interface.

### Layer responsibilities

| Layer | Owns | Must not |
| --- | --- | --- |
| Controller (`web`) | HTTP: routes, status codes, request and response DTOs, `@Valid` | Contain business rules or touch repositories |
| Service (`service`) | Business rules, calculations, transaction boundaries (`@Transactional`) | Know about HTTP, `ResponseEntity`, or JSON |
| Repository (`repository`) | Data access through Spring Data JPA interfaces | Contain business logic |
| Domain (`domain`) | JPA entities and invariants (for example, quantity must be positive) | Be returned directly from controllers |

### Principles applied

- **Separation of concerns.** Each layer has one reason to change. An HTTP change touches only controllers; a pricing rule touches only services.
- **Dependency injection through constructors.** Every class receives its collaborators as `final` constructor parameters, never through field `@Autowired`. This makes dependencies explicit and classes easy to test with plain `new` and mocks.
- **Program to interfaces (dependency inversion).** `PortfolioValuationService` depends on a `PriceProvider` interface, not a concrete class. v1 ships `DatabasePriceProvider`, which reads `instrument.current_price`. The interface is batched, `Map<String, BigDecimal> currentPrices(Set<String> tickers)`, so a valuation makes one price lookup rather than one per holding (avoiding N+1 queries, NFR-8); a ticker absent from the map is unpriced. Project 3 adds a live-feed implementation and switches beans with configuration, with no change to the service.
- **DTOs at the boundary.** Entities stay inside the application. Controllers accept and return records such as `CreateHoldingRequest` and `HoldingResponse`. This prevents leaking internal fields, avoids lazy-loading surprises during JSON serialization, and lets the database and API evolve separately.
- **Fail fast, fail uniformly.** Input is validated at the edge. Domain errors are thrown as specific exceptions (`ResourceNotFoundException`, `DuplicateResourceException`, `BusinessRuleException`) and translated to Problem Details in one `@RestControllerAdvice`.
- **Immutability by default.** DTOs are records; `BigDecimal` is immutable; entities expose behavior methods instead of public setters where practical.

### Request lifecycle

A `GET /api/v1/portfolios/{id}/valuation` call travels like this:

1. Tomcat accepts the connection and hands the request to Spring's `DispatcherServlet` on a worker thread.
2. The dispatcher matches the route to `PortfolioController.getValuation` and converts the path variable to a `Long`.
3. The controller calls `PortfolioValuationService.valuate(id)`.
4. The service opens a read-only transaction, loads the portfolio and its holdings with their instruments in one query (a `JOIN FETCH`), and asks `PriceProvider` for the prices of all its tickers in one call.
5. The service computes values with `BigDecimal` and builds a `PortfolioValuationResponse` record.
6. The transaction closes; Jackson serializes the record to JSON; the response returns with HTTP 200.
7. If the portfolio does not exist, the service throws `ResourceNotFoundException`, and the advice returns HTTP 404 as Problem Details.

### Frontend integration

The React app is a separate build in `/frontend`. In development, Vite runs on port 5173 and proxies `/api` requests to Spring on port 8080, so the browser sees one origin and no CORS configuration is needed. TypeScript interfaces in `frontend/src/api/types.ts` mirror the response DTOs; they can later be generated from the OpenAPI spec.

## 5. Domain model

Four entities cover v1: an investor owns portfolios, a portfolio holds positions, and each holding points at a shared instrument that carries the current price. Keeping price on `Instrument` rather than `Holding` means one price update revalues every portfolio that owns that ticker.

```mermaid
erDiagram
  INVESTOR ||--o{ PORTFOLIO : owns
  PORTFOLIO ||--o{ HOLDING : contains
  INSTRUMENT ||--o{ HOLDING : "is held as"
  INVESTOR {
    bigint id PK
    varchar full_name
    varchar email UK
    timestamptz created_at
    timestamptz updated_at
    bigint version
  }
  PORTFOLIO {
    bigint id PK
    bigint investor_id FK
    varchar name
    char base_currency
    timestamptz created_at
    timestamptz updated_at
    bigint version
  }
  HOLDING {
    bigint id PK
    bigint portfolio_id FK
    bigint instrument_id FK
    numeric quantity
    numeric average_cost
    timestamptz created_at
    timestamptz updated_at
    bigint version
  }
  INSTRUMENT {
    bigint id PK
    varchar ticker UK
    varchar name
    varchar asset_type
    numeric current_price
    timestamptz price_as_of
  }
```

### Constraints and types

| Table | Column or rule | Definition | Reason |
| --- | --- | --- | --- |
| investor | `email` | `VARCHAR(255) NOT NULL UNIQUE` | One account per email. |
| portfolio | `(investor_id, name)` | `UNIQUE` | An investor cannot have two portfolios with the same name. |
| portfolio | `base_currency` | `CHAR(3) NOT NULL DEFAULT 'USD'` | ISO 4217 code; only USD in v1, but the column avoids a later migration. |
| holding | `(portfolio_id, instrument_id)` | `UNIQUE` | One position per ticker per portfolio; adding more shares updates the existing row. |
| holding | `quantity` | `NUMERIC(19,6) NOT NULL CHECK (quantity > 0)` | Supports fractional shares exactly. |
| holding | `average_cost` | `NUMERIC(19,4) NOT NULL CHECK (average_cost >= 0)` | Exact money with sub-cent precision. |
| instrument | `current_price` | `NUMERIC(19,4)` | Exact money; nullable until the first price arrives. |
| instrument | `asset_type` | `VARCHAR(20)` mapped to a Java enum (`STOCK`, `ETF`, `MUTUAL_FUND`) | Stored as a string, never an ordinal, so reordering the enum cannot corrupt data. |
| all | `version` | `BIGINT` with JPA `@Version` | Optimistic locking: concurrent edits fail cleanly instead of silently overwriting. |
| all | foreign keys | Indexed; `ON DELETE CASCADE` from investor to portfolio to holding | Fast joins; deleting a portfolio removes its holdings. Instruments are never cascaded. |

### Valuation formulas

For each holding with quantity q, average cost c, and current price p:

```
marketValue      = q × p
costBasis        = q × c
gainLoss         = marketValue − costBasis
gainLossPct      = gainLoss / costBasis × 100
allocationPct(i) = marketValue(i) / Σ marketValue × 100
```

Portfolio totals are sums over holdings. Two edge cases must be handled explicitly and tested: a cost basis of zero makes `gainLossPct` null rather than dividing by zero, and a total market value of zero makes every allocation zero. A missing price marks the holding as unpriced and excludes it from totals, with a flag in the response.

### Why BigDecimal

A `double` stores numbers in binary, so 0.1 cannot be represented exactly; `0.1 + 0.2` evaluates to `0.30000000000000004`. Across thousands of positions these errors accumulate into wrong balances, which is unacceptable in finance. Use `BigDecimal` everywhere, construct it from strings (`new BigDecimal("0.10")`, never `new BigDecimal(0.1)`), compare with `compareTo` rather than `equals` (which also compares scale), and pass an explicit `MathContext` or scale and `RoundingMode` to every division.

## 6. REST API specification

The API is versioned under `/api/v1`, uses plural resource nouns, nests resources only one level deep, and returns JSON everywhere. Swagger UI will be served at `/swagger-ui.html` once springdoc is added.

### Endpoints

| Method | Path | Purpose | Success | Common errors |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/investors` | Create an investor | 201 + `Location` header | 400, 409 duplicate email |
| GET | `/api/v1/investors/{id}` | Get one investor | 200 | 404 |
| PUT | `/api/v1/investors/{id}` | Replace investor details | 200 | 400, 404, 409 |
| DELETE | `/api/v1/investors/{id}` | Delete an investor and their portfolios | 204 | 404 |
| POST | `/api/v1/investors/{investorId}/portfolios` | Create a portfolio | 201 | 400, 404, 409 duplicate name |
| GET | `/api/v1/investors/{investorId}/portfolios` | List an investor's portfolios (paged) | 200 | 404 |
| GET | `/api/v1/portfolios/{id}` | Get a portfolio with its holdings | 200 | 404 |
| PATCH | `/api/v1/portfolios/{id}` | Rename a portfolio | 200 | 400, 404, 409 |
| DELETE | `/api/v1/portfolios/{id}` | Delete a portfolio | 204 | 404 |
| GET | `/api/v1/portfolios/{id}/valuation` | Compute the valuation | 200 | 404 |
| POST | `/api/v1/portfolios/{portfolioId}/holdings` | Add a holding | 201 | 400, 404 unknown ticker, 409 duplicate ticker |
| PUT | `/api/v1/holdings/{id}` | Update quantity and average cost | 200 | 400, 404, 409 stale version |
| DELETE | `/api/v1/holdings/{id}` | Remove a holding | 204 | 404 |
| GET | `/api/v1/instruments` | List instruments (paged, filter by `ticker` prefix) | 200 | 400 |
| GET | `/api/v1/instruments/{ticker}` | Get one instrument | 200 | 404 |
| PUT | `/api/v1/instruments/{ticker}/price` | Set the current price (stand-in for a market feed) | 200 | 400, 404 |

Top-level routes like `/portfolios/{id}` exist because a portfolio id is globally unique; nesting is used only when creating or listing children, which keeps URLs short.

### Example: add a holding

Request:

```json
POST /api/v1/portfolios/42/holdings
{
  "ticker": "AAPL",
  "quantity": "10.5",
  "averageCost": "172.3400"
}
```

Response, 201 Created, `Location: /api/v1/holdings/7`:

```json
{
  "id": 7,
  "portfolioId": 42,
  "ticker": "AAPL",
  "instrumentName": "Apple Inc.",
  "quantity": "10.500000",
  "averageCost": "172.3400",
  "version": 0
}
```

Money and quantities travel as JSON strings, not numbers. JavaScript parses JSON numbers into 64-bit floats, which would reintroduce the rounding errors `BigDecimal` avoids. Configure Jackson with `@JsonFormat(shape = STRING)` on those fields, and keep them as strings in TypeScript until displayed.

### Example: valuation response

```json
{
  "portfolioId": 42,
  "currency": "USD",
  "asOf": "2026-11-30T21:00:00Z",
  "totalMarketValue": "15230.50",
  "totalCostBasis": "13100.00",
  "totalGainLoss": "2130.50",
  "totalGainLossPct": "16.26",
  "holdings": [
    {
      "ticker": "AAPL",
      "quantity": "10.500000",
      "price": "190.0000",
      "marketValue": "1995.00",
      "costBasis": "1809.57",
      "gainLoss": "185.43",
      "gainLossPct": "10.25",
      "allocationPct": "13.10",
      "priced": true
    }
  ]
}
```

The figures are illustrative; your test data defines the real ones.

### Error format

Every error follows RFC 9457 Problem Details, which Spring supports natively through `ProblemDetail`. Validation failures add an `errors` array.

```json
{
  "type": "https://portfolio-tracker.example/problems/validation",
  "title": "Validation failed",
  "status": 400,
  "detail": "2 fields are invalid",
  "instance": "/api/v1/portfolios/42/holdings",
  "errors": [
    { "field": "quantity", "message": "must be greater than 0" },
    { "field": "ticker", "message": "must not be blank" }
  ]
}
```

| Exception | HTTP status |
| --- | --- |
| `MethodArgumentNotValidException`, `ConstraintViolationException` | 400 |
| `ResourceNotFoundException` | 404 |
| `DuplicateResourceException`, `ObjectOptimisticLockingFailureException` | 409 |
| `BusinessRuleException` | 422 |
| Anything else | 500, with a generic message; the stack trace is logged, never returned |

### Pagination and sorting

List endpoints accept `page` (zero-based), `size` (default 20, max 100), and `sort` (for example `sort=name,asc`). Responses wrap results in a stable envelope rather than serializing Spring's `Page` directly, whose JSON shape is not a stable contract:

```json
{
  "content": [ ],
  "page": 0,
  "size": 20,
  "totalElements": 57,
  "totalPages": 3
}
```

## 7. Project structure and coding standards

The repository is a monorepo with the backend and frontend side by side, so one clone, one README, and one Git history tell the whole story.

### Repository layout

```
portfolio-tracker/
├── README.md
├── docker-compose.yml              # PostgreSQL for local development
├── .gitignore
├── backend/
│   ├── pom.xml
│   ├── mvnw, .mvn/
│   └── src/
│       ├── main/
│       │   ├── java/com/example/portfolio/
│       │   │   ├── PortfolioTrackerApplication.java
│       │   │   ├── config/          # Jackson, OpenAPI, bean wiring
│       │   │   ├── domain/          # JPA entities, enums
│       │   │   ├── repository/      # Spring Data interfaces
│       │   │   ├── service/         # business logic, PriceProvider
│       │   │   ├── web/             # controllers, DTO records, mappers
│       │   │   └── exception/       # custom exceptions, @RestControllerAdvice
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-dev.yml
│       │       └── db/migration/    # V1__create_schema.sql, V2__seed_instruments.sql
│       └── test/java/com/example/portfolio/
│           ├── service/             # unit tests
│           ├── web/                 # @WebMvcTest slices
│           ├── repository/          # @DataJpaTest slices
│           └── integration/         # @SpringBootTest + Testcontainers
└── frontend/
    ├── package.json
    ├── vite.config.ts               # /api proxy to :8080
    └── src/
        ├── api/                     # fetch client, types.ts, query hooks
        ├── components/
        ├── pages/
        └── main.tsx
```

Replace `com.example` with a domain you control, such as `io.github.yourname`. Packages are organized by layer here because it makes the architecture obvious while you learn. Larger codebases often package by feature (`investor/`, `portfolio/`) instead; knowing that trade-off is a good interview point.

### Naming conventions

| Thing | Convention | Example |
| --- | --- | --- |
| Entity | Singular noun | `Portfolio` |
| Repository | Entity + `Repository` | `PortfolioRepository` |
| Service | Capability + `Service` | `PortfolioValuationService` |
| Controller | Resource + `Controller` | `HoldingController` |
| Request DTO | Verb + resource + `Request` | `CreateHoldingRequest` |
| Response DTO | Resource + `Response` | `PortfolioValuationResponse` |
| Migration | `V<n>__<snake_case>.sql` | `V3__add_price_as_of.sql` |
| Test | Class under test + `Test` or `IT` | `PortfolioValuationServiceTest`, `HoldingApiIT` |
| Test method | `should<Outcome>When<Condition>` | `shouldReturn404WhenPortfolioMissing` |

### Coding standards

- Constructor injection only, with `final` fields; one public constructor means no `@Autowired` is needed.
- Classes are package-private unless another package needs them.
- No entity leaves the service layer; mapping to DTOs happens in small static mapper classes in `web`.
- `@Transactional(readOnly = true)` on read service methods; plain `@Transactional` on write methods. Never on controllers.
- No `null` returned from public methods; use `Optional` for lookups that may miss, and throw domain exceptions for required ones.
- Use SLF4J with parameterized messages (`log.info("Created portfolio {}", id)`); never log personal data such as emails.
- Externalize configuration in `application.yml`; secrets come from environment variables, never from committed files.
- Spotless enforces google-java-format on every build, so formatting is never debated in review.

### Static analysis

Schwab's engineering postings reference SonarQube for code quality, so practice against the same rules. Install the SonarLint plugin (now branded SonarQube for IDE) in IntelliJ; it flags bugs, code smells, and security issues as you type, with no server or CI needed.

- Treat every Blocker and Critical issue as a defect to fix before committing.
- Keep each method's cognitive complexity under Sonar's default limit of 15. Guard clauses and extracted methods are the usual fix.
- Read the explanation Sonar attaches to each issue. Learning why a rule exists is more valuable than silencing it.
- Never suppress a rule without a one-line comment explaining why.

### Secure coding

Schwab runs a dedicated secure software development program, so treat security as a coding standard, not a later phase. These OWASP-aligned rules apply to v1 even without authentication:

| Risk | Rule in this project |
| --- | --- |
| Injection | Use Spring Data methods and `@Query` with bound parameters only; never build SQL by string concatenation. |
| Bad input | Validate every request DTO with Bean Validation; set size limits on every string field. |
| Information leakage | Never return stack traces or exception messages from the 500 handler; log them server-side with a correlation id. |
| Sensitive data exposure | Never log emails or other personal data; never return entity internals such as `version` unless the client needs them. |
| Secrets in code | Database credentials come from environment variables; `.env` files are in `.gitignore`. |
| Vulnerable dependencies | Use the Spring Boot parent to manage versions; run `./mvnw versions:display-dependency-updates` weekly and review what changed. |
| Mass assignment | Map request DTOs to entities field by field; never bind request bodies directly onto entities. |

### Git workflow

Work on short-lived branches named `feature/<short-description>` and merge to `main` through pull requests, even when working alone; reviewing your own diff catches mistakes. Write commits in the Conventional Commits style, which makes history readable and enables automatic changelogs:

```
feat(holdings): add endpoint to create a holding
fix(valuation): avoid divide-by-zero when cost basis is 0
test(portfolio): add Testcontainers integration test
refactor(web): extract HoldingMapper
docs(readme): add local setup steps
```

Commit small, working increments. Every commit on `main` should build and pass its tests.

## 8. Testing strategy

The test suite follows the test pyramid: many fast unit tests at the base, fewer slice tests in the middle, and a small number of full integration tests at the top. Fast tests give quick feedback while coding; slow tests prove the pieces work together.

| Level | Annotation and tools | What it proves | Spring context | Typical speed |
| --- | --- | --- | --- | --- |
| Unit | JUnit 5, Mockito, AssertJ; no Spring | Valuation math, edge cases, service rules with mocked repositories | None | Milliseconds |
| Web slice | `@WebMvcTest` + `MockMvc`, service mocked with `@MockitoBean` | Routing, status codes, JSON shape, validation, error mapping | Web layer only | Under 1 second each |
| Persistence slice | `@DataJpaTest` + Testcontainers PostgreSQL | Queries, constraints, `JOIN FETCH`, migrations apply cleanly | JPA layer only | Seconds |
| Integration | `@SpringBootTest(webEnvironment = RANDOM_PORT)` + Testcontainers + `RestClient` | A real HTTP call through every layer to a real database | Full | Seconds |
| Frontend | Vitest + React Testing Library | Components render data, loading, and error states | n/a | Milliseconds |

### Rules

- Every service method has unit tests for the normal path and each edge case, written in Arrange, Act, Assert order.
- Valuation tests compare `BigDecimal` with `isEqualByComparingTo` in AssertJ, never `isEqualTo`, because `2.50` and `2.5` differ in scale.
- Persistence and integration tests run against PostgreSQL in Testcontainers, never H2. H2 behaves differently on types, constraints, and SQL dialect, so passing H2 tests can hide real bugs.
- Each test sets up its own data; tests never depend on execution order. Integration tests clean tables between runs.
- Use `@ServiceConnection` on the container so Spring Boot wires the datasource automatically.
- JaCoCo reports coverage on `mvn verify`; the build fails if service-layer line coverage drops below 80%.
- Run unit tests with Maven Surefire (`*Test`) and integration tests with Failsafe (`*IT`), so `mvn test` stays fast.

### Must-have test cases

- [ ] Valuation with several holdings returns correct totals, gain or loss, and allocations that sum to 100%.
- [ ] Cost basis of zero returns a null gain percent instead of throwing.
- [ ] Missing price marks the holding unpriced and excludes it from totals.
- [ ] Creating a holding with a negative quantity returns 400 with a field error.
- [ ] Adding a ticker that already exists in the portfolio returns 409.
- [ ] Requesting a missing portfolio returns 404 as Problem Details.
- [ ] Two concurrent updates to the same holding: the second gets 409 from optimistic locking.
- [ ] Loading a valuation for 100 holdings issues a constant number of SQL queries (verify with Hibernate statistics).

## 9. Build plan

The build runs in eight phases over about 15 working days, each ending with something that runs and is committed. Do the phases in order: each one depends on the last, and the early phases teach the Spring concepts the later ones assume. If you fall behind, trim the frontend in Phase 6, never the tests or the Pega preparation in section 10.

### How to work each phase

Every phase follows the same spec-driven loop, which mirrors the disciplined, AI-assisted workflow Schwab's posting describes. You own every line that merges, whether you typed it or an AI tool suggested it.

1. **Specify.** Before coding, write or reread the phase's acceptance criteria in Given/When/Then form. Add any edge cases you discover.
2. **Test first where it pays.** Turn the criteria into failing tests, at least for business logic.
3. **Implement with assistance.** Use Claude Code, Copilot, or another tool to draft code against the spec and tests.
4. **Validate as the owner.** Read every generated line, explain it to yourself, refactor it to the standards in section 7, and run the tests. If you can't explain a line, don't merge it.
5. **Gate.** Run `./mvnw verify`, clear SonarLint issues, and review your own pull request diff.
6. **Record.** Note any decision worth remembering in the README or a short architecture decision record.

In Phase 0, create a `CLAUDE.md` at the repository root. It holds the project's shared AI instructions: the stack, the package layout, the coding standards and secure coding rules from section 7, the testing rules from section 8, and commands to build and test. Update it whenever a convention changes, the same way a team maintains shared prompting guidelines. It gives AI tools the same context a new teammate would need, and it's a concrete artifact to show in an interview.

### Phase 0: Environment and skeleton (day 1)

- [ ] Install JDK 21 (Temurin), IntelliJ IDEA Community, Docker Desktop, Node LTS, and Git.
- [ ] Generate the backend at start.spring.io: Maven, Java 21, group `io.github.<you>`, artifact `portfolio-tracker`. Dependencies: Spring Web, Spring Data JPA, Validation, PostgreSQL Driver, Flyway Migration, Testcontainers.
- [ ] Create the monorepo layout from section 7 and a `.gitignore` covering `target/`, `node_modules/`, and IDE files.
- [ ] Write `docker-compose.yml` with a `postgres:16` service, a named volume, and credentials passed through environment variables.
- [ ] Configure `application.yml` with the datasource and `spring.jpa.hibernate.ddl-auto: validate`.
- [ ] Run `docker compose up -d` and `./mvnw spring-boot:run`; confirm the app starts.

Concepts: Maven's build lifecycle (validate, compile, test, package, verify), dependency management and transitive dependencies, Spring Boot starters and auto-configuration.

Acceptance criteria:

- Given Docker is running, when I run `docker compose up -d` and `./mvnw spring-boot:run`, then the app starts and connects to PostgreSQL with no errors.
- Given a fresh clone, when I open `CLAUDE.md`, then it lists the stack, package layout, standards, and build commands.
- The first commit is on `main`.

### Phase 1: Spring core fundamentals (day 2)

This is a learning spike before the real features. Build it in a scratch package, then delete or keep it as the real `PriceProvider`.

- [ ] Read how `@SpringBootApplication` combines `@Configuration`, `@EnableAutoConfiguration`, and `@ComponentScan`.
- [ ] Write a `PriceProvider` interface with two implementations, both annotated `@Component`, and watch startup fail with `NoUniqueBeanDefinitionException`.
- [ ] Resolve it three ways in turn: `@Primary`, `@Qualifier`, and `@ConditionalOnProperty(name = "pricing.source")`. Keep the property approach.
- [ ] Add a `@Bean` method in a `@Configuration` class and observe it as a singleton by logging its identity hash from two injection points.
- [ ] Create a `dev` profile with `application-dev.yml` and switch it on with `spring.profiles.active`.
- [ ] Turn on `debug: true` once and read the auto-configuration report.

Concepts: Inversion of Control, the ApplicationContext as a bean registry, bean scopes, the bean lifecycle, why constructor injection beats field injection, and how Spring creates proxies for features like `@Transactional`.

Acceptance criteria:

- Given two `PriceProvider` beans, when `pricing.source` is set to `database`, then the database implementation is injected; when the property changes, the other one is.
- I can explain, without notes, how Spring decided which bean to inject.

### Phase 2: Schema, entities, and repositories (days 3 and 4)

- [ ] Write `V1__create_schema.sql` with all four tables, constraints, and foreign key indexes from section 5.
- [ ] Write `V2__seed_instruments.sql` with 10 to 20 well-known tickers and sample prices.
- [ ] Create entities `Investor`, `Portfolio`, `Holding`, `Instrument`, and enum `AssetType`. Use `@ManyToOne(fetch = LAZY)` on every many-to-one, `@Enumerated(EnumType.STRING)`, and `@Version`.
- [ ] Implement `equals` and `hashCode` on entities using the id only, with a null-safe check, and understand why.
- [ ] Create Spring Data repositories. Add `findByIdWithHoldings` using `@Query` with `JOIN FETCH` for portfolio, holdings, and instruments.
- [ ] Write `@DataJpaTest` tests with Testcontainers: save and load each entity, prove the unique constraints throw, prove `findByIdWithHoldings` runs one query.

Concepts: relational modeling and normalization to third normal form, primary and foreign keys, B-tree indexes, the object-relational impedance mismatch, lazy versus eager loading, the persistence context as a first-level cache, and the N+1 query problem.

Acceptance criteria:

- Given the Flyway migrations, when the app starts with `ddl-auto: validate`, then Hibernate reports no mismatch between entities and schema.
- Given a portfolio with holdings, when `findByIdWithHoldings` runs, then exactly one SQL query executes.
- Given a duplicate email, or a duplicate ticker in one portfolio, when it is saved, then the database rejects it.
- `./mvnw verify` passes.

### Phase 3: Investor and portfolio API (days 5 and 6)

- [ ] Create request and response records with Bean Validation annotations (`@NotBlank`, `@Email`, `@Size`).
- [ ] Write mapper classes from entity to response DTO.
- [ ] Implement `InvestorService` and `PortfolioService` with `@Transactional` boundaries, throwing `ResourceNotFoundException` and `DuplicateResourceException`.
- [ ] Implement `InvestorController` and `PortfolioController` per section 6, returning 201 with a `Location` header on create.
- [ ] Build `GlobalExceptionHandler` with `@RestControllerAdvice`, returning `ProblemDetail` for every case in the error table.
- [ ] Add the pagination envelope record and use it on list endpoints.
- [ ] Write `@WebMvcTest` tests for each endpoint's success, validation failure, and not-found paths.
- [ ] Write unit tests for both services.

Concepts: HTTP method semantics, safety, and idempotency (PUT is idempotent, POST is not), status code meaning, REST resource modeling, and the boundary between transport and domain.

Acceptance criteria:

- Given a valid create request, when it is posted, then the API returns 201 with a `Location` header.
- Given an invalid request, when it is posted, then the API returns 400 Problem Details listing each invalid field.
- Given an id that does not exist, when it is requested, then the API returns 404 Problem Details.
- Given more than 20 portfolios, when they are listed with no parameters, then the first 20 return inside the pagination envelope.

### Phase 4: Holdings and valuation (days 7 to 9)

This is the heart of the project and the most interview-relevant phase.

- [ ] Implement holding endpoints. Resolve the ticker to an `Instrument`; unknown tickers return 404.
- [ ] Map the unique constraint violation on `(portfolio_id, instrument_id)` to 409. Decide and document whether duplicates are rejected or merged (recommended for v1: rejected).
- [ ] Implement `DatabasePriceProvider` behind the `PriceProvider` interface.
- [ ] Implement `PortfolioValuationService`: load with one query, compute with `BigDecimal`, round only when building the response, handle the edge cases in section 5.
- [ ] Write the valuation unit tests first, before the implementation, from hand-calculated expected values.
- [ ] Configure Jackson to write `BigDecimal` fields as strings.
- [ ] Add the price update endpoint so you can watch valuations change.
- [ ] Prove optimistic locking: update a holding with a stale `version` and confirm a 409.

Concepts: IEEE 754 floating point and why it fails for money, rounding modes, ACID transactions, transaction isolation levels and the anomalies they prevent, optimistic versus pessimistic locking, and test-driven development.

Acceptance criteria:

- Given a test portfolio with hand-calculated expected values, when its valuation is requested, then every figure matches to the cent and allocations sum to 100%.
- Given a holding with a cost basis of zero, when the portfolio is valued, then that holding's gain percent is null.
- Given an instrument with no price, when the portfolio is valued, then the holding is flagged unpriced and excluded from totals.
- Given a holding update carrying a stale version, when it is submitted, then the API returns 409.
- Every money and quantity field appears in JSON as a string.

### Phase 5: Integration tests, docs, and quality gates (day 10)

- [ ] Write `@SpringBootTest` integration tests that run the full user journey over real HTTP: create an investor, a portfolio, two holdings, then fetch the valuation.
- [ ] Add `springdoc-openapi-starter-webmvc-ui`; annotate controllers with `@Operation` and `@Tag` where the generated docs are unclear.
- [ ] Add the Spotless and JaCoCo Maven plugins with the 80% service coverage rule.
- [ ] Split unit and integration test runs between Surefire and Failsafe.

Concepts: the test pyramid, API contracts, and quality gates as automated, objective standards.

Acceptance criteria:

- When I run `./mvnw verify`, then formatting, unit tests, integration tests, and the coverage gate all run and pass in one command.
- Given the running app, when I open Swagger UI, then every endpoint is documented with its request and response shapes.
- SonarLint shows no Blocker or Critical issues in the codebase.

### Phase 6: React frontend (days 11 to 13)

- [ ] Scaffold with `npm create vite@latest frontend -- --template react-ts`.
- [ ] Configure the Vite proxy for `/api` to `http://localhost:8080`.
- [ ] Write `types.ts` mirroring the response DTOs, with money fields typed as `string`.
- [ ] Write a small `apiClient` that throws a typed error carrying the Problem Details body.
- [ ] Add TanStack Query hooks: `usePortfolios`, `usePortfolioValuation`, `useCreateHolding`, and so on. Invalidate the valuation query after any holding change.
- [ ] Build three pages: a portfolio list, a portfolio detail page with the valuation summary and holdings table, and a form to add or edit a holding that shows field errors from the API.
- [ ] Format money with `Intl.NumberFormat` for display only; never do arithmetic on money in the browser.
- [ ] Add a few Vitest tests for the holdings table and the form's error display.

Concepts: client-server separation, same-origin policy and CORS, server-state caching and invalidation, and why the backend is the single source of truth for calculations.

Acceptance criteria:

- Given the backend is running, when I create a portfolio and add holdings in the browser, then the valuation updates without a page reload.
- Given invalid holding input, when it is submitted, then the form shows the API's field errors beside the matching fields.
- Given the backend is stopped, when a page loads, then the UI shows a readable error instead of a blank page.

### Phase 7: Polish and present (days 14 and 15)

- [ ] Write the README: one-paragraph summary, architecture diagram, tech stack, local setup in at most three commands, API overview with a link to Swagger UI, testing approach, and the roadmap.
- [ ] Add a demo seed (a `dev`-profile migration or a `CommandLineRunner`) that creates a sample investor and portfolio.
- [ ] Review every pull request diff as if a stranger wrote it; fix naming, dead code, and missing tests.
- [ ] Record a 2-minute screen capture of the app and the test run.
- [ ] Tag the release `v1.0.0`.

Acceptance criteria:

- Given someone who has never seen the repository, when they follow the README, then they can run the app and explain its design within 10 minutes.
- The release is tagged `v1.0.0`.

## 10. Interview talking points and roadmap

The strongest interview answers connect a design decision to the problem it prevents. Practice each of these out loud in two minutes or less, pointing at your own code.

| Topic | The question you may hear | What to show from this project |
| --- | --- | --- |
| Dependency injection | How does Spring wire your objects? | Constructor injection, and how `@ConditionalOnProperty` chooses the `PriceProvider`. |
| Transactions | Why didn't your `@Transactional` work? | Spring applies it through a proxy, so a call from one method to another in the same class bypasses it. Read-only transactions on reads. |
| JPA performance | What is the N+1 problem? | The `JOIN FETCH` query and the test proving valuation runs a constant number of queries. |
| Concurrency | Two users edit the same record at once. What happens? | `@Version` optimistic locking and the 409 integration test. |
| Money | Why not `double`? | The `0.1 + 0.2` example, `BigDecimal` from strings, `compareTo`, and money as JSON strings. |
| API design | How do you design and version a REST API? | `/api/v1`, status codes, Problem Details, and the pagination envelope. |
| Architecture | Why separate DTOs from entities? | Stable contract, no leaked fields, no lazy-loading errors during serialization. |
| Testing | How do you test a Spring app? | The pyramid, slice tests, and Testcontainers instead of H2, with the reason. |
| Extensibility | How would you add live prices? | Implement a new `PriceProvider`; the valuation service does not change. |

### Talking points for this role

The posting stresses AI-assisted development, code ownership, and quality gates, so prepare these too.

| Topic | The question you may hear | What to show from this project |
| --- | --- | --- |
| AI-assisted development | How do you use AI tools responsibly? | The spec-driven loop in section 9, `CLAUDE.md` as shared instructions, and an example where you rejected or rewrote generated code. |
| Code ownership | How do you know AI-generated code is correct? | Acceptance criteria written before code, tests that encode them, and reading every line before merging. |
| Static analysis | Have you used SonarQube? | SonarLint findings you fixed, such as reducing cognitive complexity with guard clauses. |
| Secure coding | How do you write secure code? | The secure coding table in section 7: bound parameters, validation, no leaked stack traces, secrets out of the repo. |
| Code review | Review this controller. | Spot business logic in controllers, entities returned directly, missing validation, `double` for money, and swallowed exceptions. |

### Pega preparation track

The role sits on a Pega platform team, so budget 2 to 3 days of the schedule for Pega fundamentals, either as 45 minutes a day alongside the phases or by trimming Phase 6 to the portfolio list and detail pages. Pega Academy's courses are free; start with its introductory system architect learning path.

| Concept | What to understand |
| --- | --- |
| Case management | Case types and their lifecycle of stages, processes, and steps. |
| Data model | Data types, properties, and data pages for loading data from systems of record. |
| Rules and rulesets | How applications are built from versioned rules, and how rule resolution picks one. |
| Declarative logic | Declare expressions, decision tables, and decision trees in place of hand-written code. |
| Integrations | REST and SOAP connectors that call external services. |
| Guardrails | Automated compliance checks and the guardrail score that flag risky rules. |
| Testing | PegaUnit test cases for rules and flows. |

The link between the two halves of your prep is worth saying out loud: a Pega connector calling a REST service is exactly the client of an API like the one you built. Being able to discuss both sides of that integration, including contracts, error formats, and validation, is a strong position for a Java candidate on a Pega team.

### Roadmap after v1

Each later project builds on this codebase and maps to the enterprise gaps listed in the overview.

1. Trade order management: order lifecycle, cash balances, and stricter transaction handling.
2. Live market data: a `PriceProvider` backed by an external API, with caching and Resilience4j.
3. Security: Spring Security with JWT or OAuth2, role-based access, and an audit trail.
4. End-of-day batch: Spring Batch for statements and reconciliation.
5. Event-driven settlement: Kafka between services, idempotent consumers, and the outbox pattern.
6. Operations: Docker images, GitHub Actions CI, Actuator, Micrometer, and Prometheus with Grafana.
