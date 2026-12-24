# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Personal finance manager ("Projeto de Gerenciamento Financeiro") — a Spring Boot 3.3.2 REST API on Java 17 (Maven) plus a React frontend in `frontend/`. Code, comments, UI text, API error messages and commit messages are mostly in Portuguese.

## Commands

Use the Maven wrapper (`mvnw.cmd` on Windows, `./mvnw` in Git Bash):

- Run the app: `./mvnw spring-boot:run` (serves on **port 3000**, not 8080)
- Build: `./mvnw clean package`
- All tests: `./mvnw test`
- Single test class / method: `./mvnw test -Dtest=FinanceApiTests` or `-Dtest=FinanceApiTests#dashboardSummarizesTheMonth`

There is no linter or formatter configured for the backend. Frontend (`frontend/`, React + TS + Vite): `npm run dev` (proxies `/api` to `localhost:3000`), `npm run build` (runs `tsc -b` first), `npm run lint` (oxlint).

### Docker

Copy `.env.example` to `.env` first.

- Production: `docker compose up -d --build` — Postgres + Spring jar + React built and served by nginx on `FRONTEND_PORT` (80; on this machine port 80 is taken by a local Apache, so set `FRONTEND_PORT=8081` or similar)
- Dev: `docker compose -f docker-compose.dev.yml up -d --build` — the backend runs `mvn spring-boot:run` with the repo mounted (devtools restarts when `target/classes` changes, so recompile from the IDE); Vite on 5173 (runs `npm install` on start so the named `node_modules` volume picks up new deps)

The root `Dockerfile` (Spring) and `frontend/Dockerfile` are multi-stage with `development`/`production` targets, following the pattern of the sibling project `Catalog-AMCG`. The frontend calls `/api/*`; nginx (prod) and the Vite proxy (dev) **strip the `/api` prefix** before forwarding to `backend:3000`, so Spring controllers are mapped without `/api`.

When testing with `curl` from Git Bash on Windows, accented characters are not sent as UTF-8 (Jackson answers 400 "Requisição mal formatada"); use Node `fetch` for payloads with accents.

## Architecture

Single-user app (no auth yet): manual income/expense tracking with a monthly dashboard, per-category budgets, savings goals, open-ended fixed entries, piggy banks ("cofrinhos") that earn a % of the CDI, wallets and CSV export.

### Backend (`com.paraizo.gerenciado_financeiro`)

Layered: `controllers/` -> `services/` -> `repositories/` (Spring Data JPA) -> `domain/<aggregate>/` entities. Controllers never return entities: request/response records live in `dto/` (grouped per aggregate, e.g. `TransactionDtos.TransactionRequest`). `exceptions/GlobalExceptionHandler` maps `NotFoundException` -> 404, `BusinessException` -> 409 and bean-validation errors -> 400, always as `{message, fields}`.

Domain: `Wallet` 1—N `Transaction` N—1 `Category`; `Budget` = limit for one EXPENSE category in one month (unique per category/year/month, `PUT /budgets` upserts); `Goal` = savings target whose `savedAmount` changes via `POST /goals/{id}/movements` (not linked to transactions); `Recurrence` = open-ended monthly fixed entry; `PiggyBank` + `PiggyBankMovement` = cofrinho and its deposits/withdrawals; `CdiRate` = cached daily CDI. `User` exists but is unused.

Non-obvious rules:
- Amounts are always positive `BigDecimal`; the sign comes from `TransactionType`. A transaction's category must have the same type (409 otherwise).
- Columns are `amount` / `transaction_date` / `budget_year` / `budget_month` because `value`, `date`, `year`, `month` are reserved in H2 — keep that in mind when adding fields.
- Creating a transaction with `repeatMode` INSTALLMENT (total split into N monthly parts, rounding remainder on the 1st, description suffixed `(i/N)`) or RECURRING (same amount for N months) creates N rows sharing a `groupId`. FIXED (no end) creates a `Recurrence` instead; its occurrences are materialized lazily.
- PUT/DELETE `/transactions/{id}` take `?scope=SINGLE|FUTURE|ALL` (default SINGLE). On a recurrence row, FUTURE ends the recurrence the day before (delete) or rewrites the template plus later rows (update); ALL removes/rewrites everything. FUTURE/ALL updates are 409 on non-recurrence rows.
- **Read paths generate rows before querying**: `TransactionService.findInMonth`, `DashboardService.summary` and `WalletService.list` call `RecurrenceService.generateUntil(month)` (at least up to the current month, capped at +120 months) and `PiggyBankService.syncYields()`. Those reads are therefore `@Transactional` (not readOnly). `RecurrenceService`/`PiggyBankService` depend only on repositories to avoid bean cycles. Recurrence generation continues from `generatedCount` (deleted occurrences never come back) under a pessimistic lock; `(recurrence_id, recurrence_seq)` is unique.
- Cofrinhos: `YieldCalculator` compounds daily (balance x CDI of the day x % of CDI; deposits earn on their own day, today hasn't accrued yet). Each month's total, rounded to cents, is upserted as an INCOME transaction (category "Rendimentos", created on demand, `piggy_bank_id` + `yield_month` unique). The current month is dated today and keeps changing. Everything is recomputed on every sync, so back-dated movements and late CDI data fix past months. Yield rows can't be edited/deleted (409). Changing the % of CDI adds a `RatePeriod` from today (the past is unchanged). Movements are not income/expense; `affectsWallet` moves money out of/into the wallet balance, and yield rows are excluded from wallet balances (the money is in the cofrinho). Dashboard `totalBalance` = free wallet money; `savedBalance` = cofrinhos.
- `CdiService` reads SGS series 12 (`api.bcb.gov.br/dados/serie/bcdata.sgs.12/dados`, % per business day, max 3-year windows) into `cdi_rate`, retrying at most hourly. Weekdays outside the cached range use `app.cdi.fallback-annual-rate` and are flagged `estimated`; inside it, a missing day is a holiday. `app.cdi.fetch-enabled=false` in tests (seed `CdiRate` rows instead).
- Colors are stored as `colorSlot` 1–8 (categories, goals, cofrinhos), never hex: the frontend maps them to `--series-N` CSS vars from a colorblind-validated palette with separate light/dark values. Keep the slot order.
- "Today" comes from the injected `Clock` bean (`app.timezone`, default America/Sao_Paulo) — use it instead of `LocalDate.now()`. Wallet balances only count transactions (and cofrinho movements) up to today; the dashboard's daily average and projection exclude future-dated (scheduled) rows, and the projection is only returned from day 7 of the current month.
- `DataSeeder` creates default categories + one wallet when the DB is empty (`app.seed.enabled=false` disables it; tests do).
- Months travel as `YearMonth` strings `yyyy-MM` (`?month=2026-03`).

Tests: `FinanceApiTests` is a MockMvc integration suite on H2 with a fixed `Clock` (2026-03-15) — add API-level tests there.

### Frontend (`frontend/src`)

React 19 + react-router + recharts, plain CSS (`index.css` holds all tokens and component styles; light/dark via `prefers-color-scheme`). `api/client.ts` is the only place that calls `fetch`; `lib/useAsync` loads data (keeps previous data visible while refetching); the selected month is shared via `lib/MonthContext` (`useMonth`). One page per route in `pages/` (`/`, `/transacoes`, `/fixos`, `/orcamentos`, `/cofrinhos`, `/metas`, `/categorias`, `/contas`). The cofrinho simulator (`lib/savings.ts`) runs client-side from `effectiveAnnualRate`, with the regressive fixed-income IR table. Money inputs accept pt-BR format and go through `lib/format.parseMoney`. Status colors (good/warning/critical) always come with an icon + text (`StatusBadge`).

### Persistence

`application.properties` defaults to in-memory H2 (`jdbc:h2:mem:gerenciado`, user `sa`, empty password; console at `/h2-console`) for local runs and tests — data is lost on restart. Under Docker, compose overrides it with PostgreSQL 16 via `SPRING_DATASOURCE_*` env vars (from `.env`); the schema is created by `ddl-auto=update` (no migrations tool, so renamed/removed columns are left behind in existing Postgres volumes).

Lombok is wired as an annotation processor in `maven-compiler-plugin`; the IDE needs Lombok support enabled. `UsersController` (`/hello-world`) is leftover placeholder code.
