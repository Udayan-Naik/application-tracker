# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Single-user, local-first job application tracker. Three clients share one Spring Boot backend (Java 25, Spring Boot 4.x, Spring AI, Postgres, Flyway):

- `extension/` — Chrome/Brave extension (plain JS, no build) that logs applications and calls AI parsing.
- `frontend/` — React 18 + Vite + Tailwind 4 SPA (Today feed, Applications, Settings).
- Backend — REST API, daily job-feed pipeline, AI scoring.

`README.md` is partly stale: it describes RemoteOK/Adzuna sources and a `domain/ tracking/ ingestion/` package layout that no longer exists. Trust the code. `TASKS.md` is the backlog; `docs/design/daily-job-feed.md` is the feed design doc. `handoff-docs/` is gitignored session notes.

## Commands

```bash
docker compose up -d                 # Postgres on :5432 (db/user/password all "jobtracker")
./mvnw spring-boot:run               # backend on :8080 (Flyway migrates on start)
./mvnw test                          # all tests (plain unit tests; Testcontainers is commented out in pom.xml)
./mvnw test -Dtest=FreehireClientTest                   # one test class
./mvnw test -Dtest=PreferencesServiceTest#methodName    # one test method

cd frontend && npm install
npm run dev                          # Vite on :5173 at /app/, proxies API paths to :8080
npm run build                        # tsc -b && vite build -> src/main/resources/static/app/ (gitignored)

python3 scripts/freehire_tags.py     # inspects freehire's real skill tags vs. our skill catalog
```

There is no linter configured. Config is env-driven (`application.yaml`): `API_TOKEN`, `EXTENSION_ORIGIN`, `DB_*`, `GEMINI_API_KEY`, `GEMINI_MODEL`, `AI_CHAT_PROVIDER` (`google-genai` default, `ollama` for local), `FREEHIRE_API_KEY`.

## Architecture

Code lives in `src/main/java/com/udayan/job_tracker/` (layers: controller, service, repository, model, dto, integration, security).

**Auth:** every route except `/app/**`, `/actuator/health`, `/error` needs `Authorization: Bearer <API_TOKEN>` (`ApiTokenFilter`); anything not explicitly listed in `SecurityConfig` is `denyAll`. **Adding a new controller path requires adding it to `SecurityConfig`'s authenticated matchers**, or it will be denied. CORS allows only the extension origin (`CorsConfig`). The SPA is served by Spring from `/app/` and `AppRouteController` forwards client-side routes to `index.html`. Vite's dev proxy has its own `API_PATHS` list in `frontend/vite.config.ts` that must also include any new API path.

**Two domains in one DB:**
1. *Applications* (`Job`, `StatusHistory`, `ApplicationService`, `ApplicationController`) — manual logging from the extension, CSV import, status changes with history. `OllamaJobParser`/`JobPageParser` do AI field extraction from page text.
2. *Daily job feed* — a staged pipeline orchestrated by `FeedService.refresh`, run in the background by `FeedRunService` (single-thread executor, one run at a time, client polls for progress; `FeedController` exposes it):
   1. `FeedFetcher` — reads `Profile` + `SearchPreferences`, calls each `JobFeedClient` (currently `FreehireClient`), stores `RawListing` rows. A failing source is recorded and skipped.
   2. `FeedProcessor` — normalizes raw rows (`FreehireNormalizer`) into deduplicated `Listing`s; per-row transactions, retried up to 3 attempts then FAILED.
   3. `RuleScoringService` — deterministic score against the profile.
   4. `ListingScoringService` + `integration/gemini/*` — AI second-stage scoring of the rule-scored shortlist in batches; only validated scores saved; a quota error stops the run.
   5. `FeedService` selects the day's top N listings (daily limit from preferences). `ListingApplyService` converts a listing into a tracked application.

   New `JobFeedClient` implementations are auto-collected by `FeedFetcher` keyed on `source()` (`FeedSource` enum).

**Skills catalog:** profile skills are picked from a fixed `SkillCatalog` (tables from migrations V9/V10, `SkillTags`), not free text, so they match freehire's tags exactly — no alias mapping is applied when querying freehire. The frontend counterpart is `settings/SkillPicker.tsx`.

**DB:** schema changes go only in new Flyway migrations (`src/main/resources/db/migration/V<n>__*.sql`, currently up to V10); Hibernate is `ddl-auto: validate`, so entity and migration must agree. Sample API payloads for tests live in `src/main/resources/json_responses/`.

**Scheduling:** `jobtracker.ingestion.cron` exists in config but no `@Scheduled` job is wired yet; refreshes are on-demand via the API.

## Conventions

- Work happens on feature branches (`feature/...`), one per TASKS.md item/PR.
- JSON uses Jackson 3 (`tools.jackson.databind`), not `com.fasterxml`.
- Tests are in `src/test/java/...` mirroring main packages; HTTP clients and the Gemini score parser are tested against fixture JSON rather than live services.


## Miscellaneous
handoff skill should create the files under ./handoff-docs