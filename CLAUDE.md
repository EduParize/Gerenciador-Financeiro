# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Personal finance manager ("Projeto de Gerenciamento Financeiro") — a Spring Boot 3.3.2 REST API on Java 17, built with Maven. Code, comments and commit messages are mostly in Portuguese.

## Commands

Use the Maven wrapper (`mvnw.cmd` on Windows, `./mvnw` in Git Bash):

- Run the app: `./mvnw spring-boot:run` (serves on **port 3000**, not 8080)
- Build: `./mvnw clean package`
- All tests: `./mvnw test`
- Single test class / method: `./mvnw test -Dtest=GerenciadoFinanceiroApplicationTests` or `-Dtest=ClassName#methodName`

There is no linter or formatter configured for the backend. Frontend (`frontend/`, React + TS + Vite): `npm run dev`, `npm run build`, `npm run lint` (oxlint).

### Docker

Copy `.env.example` to `.env` first.

- Production: `docker compose up -d --build` — Postgres + Spring jar + React built and served by nginx on `FRONTEND_PORT` (80; on this machine port 80 is taken by a local Apache, so set `FRONTEND_PORT=8081` or similar)
- Dev: `docker compose -f docker-compose.dev.yml up -d --build` — the backend runs `mvn spring-boot:run` with the repo mounted (devtools restarts when `target/classes` changes, so recompile from the IDE); Vite on 5173

The root `Dockerfile` (Spring) and `frontend/Dockerfile` are multi-stage with `development`/`production` targets, following the pattern of the sibling project `Catalog-AMCG`. The frontend calls `/api/*`; nginx (prod) and the Vite proxy (dev) **strip the `/api` prefix** before forwarding to `backend:3000`, so Spring controllers are mapped without `/api`.

## Architecture

Base package: `com.paraizo.gerenciado_financeiro`, organized by layer:

- `controllers/` — `@RestController` classes
- `services/` — `@Service` business logic
- `configurations/` — `@Configuration` beans
- `domain/<aggregate>/` — JPA entities, one subpackage per aggregate (`user`, `wallet`, `transaction`, `category`)

There is no repository (Spring Data) layer yet; entities exist but nothing persists them.

### Domain model

`User` 1—N `Wallet` 1—N `Transaction` N—1 `Category`.

- All entities use `UUID` ids (`GenerationType.UUID`) and Lombok `@Getter/@Setter/@AllArgsConstructor/@NoArgsConstructor`.
- `Transaction` has a `TransactionType` enum (`INCOME`/`EXPENSE`, stored as STRING), `BigDecimal value`, `LocalDate date`.
- Relationships are bidirectional (`mappedBy` on the `@OneToMany` side); beware infinite recursion if serializing entities directly to JSON.
- Table names: `users`, `wallet`, `transactions`, `category`.

### Persistence

`application.properties` defaults to in-memory H2 (`jdbc:h2:mem:gerenciado`, user `sa`, empty password; console at `/h2-console`) for local runs and tests — data is lost on restart. Under Docker, compose overrides it with PostgreSQL 16 via `SPRING_DATASOURCE_*` env vars (from `.env`); the schema is still created by `ddl-auto=update` (no migrations tool).

### Current state

`UsersController` (mapped at `/hello-world`) and `UsersService` are still placeholder/hello-world code, not a real user CRUD. `UsersService.helloWorld` is `static` and is called statically from the controller, so the injected service field is unused. The only test is the default `contextLoads`.

Lombok is wired as an annotation processor in `maven-compiler-plugin`; the IDE needs Lombok support enabled.
