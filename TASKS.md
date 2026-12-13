# Tasks

Feature requests and tasks for the application tracker. Each item becomes its own branch and PR.

Status key: `[x]` done, `[ ]` to do, `[~]` in progress.

## Done

- [x] Backend: Spring Boot app with Postgres, Flyway migrations (V1 schema, V2 manual source and status checks)
- [x] `POST /applications` logs a job, with duplicate detection
- [x] Status history recorded in `status_history`
- [x] `GET /applications` lists all jobs
- [x] Google Sheets removed; Postgres is the only store
- [x] One-time CSV import of existing applications (`IMPORT_APPLICATIONS_CSV`, off by default)
- [x] Chrome extension posts jobs to the backend, with CORS limited to the extension's origin
- [x] Service account key moved out of the extension
- [x] `GET /applications/by-url` and `PATCH /applications/{id}/status` endpoints

## In progress

Nothing right now.

## To do

### Tracking

- [ ] Show status history for a job (timeline in the popup or the list endpoint)
- [ ] Add interview and offer dates
- [ ] Follow-up reminders for applications with no update after 14 days
- [ ] Filter `GET /applications` by status

### Extension

- [ ] Popup status: show the current status of an already-logged job and let you change it (`feature/popup-status`, backlog)
- [ ] Keyboard shortcut to log a job
- [ ] Remember the last-used status and job type
- [ ] Warn when the backend is unreachable, instead of a generic error

### AI-assisted parsing (fallback when auto-fill fails)

Decisions: an "AI fill" button is always visible in the popup. The extension sends cleaned page text to the backend, and the backend calls Ollama (local) for extraction. Only `company`, `title`, `location`, `date`, `experience`, `jobType`, and `url` are requested. The model's output is validated before use, and the user reviews the filled fields before clicking Log. Page text is treated as untrusted. The AI provider sits behind an interface so a hosted provider can be added later.

- [ ] Extension: "AI fill" button, always visible, that sends cleaned page text (scripts, styles, and navigation removed, capped around 8,000 characters) to the backend
- [ ] Backend: endpoint that accepts page text and URL, behind the existing token auth
- [ ] Backend: Ollama client with a model name and base URL in `application.yaml`
- [ ] Backend: prompt that puts page text in a separated block and asks for strict JSON only
- [ ] Backend: validate the response (known fields only, correct types, date format) and return nulls for anything missing or doubtful
- [ ] Backend: cache results by URL so repeated parses don't call the model again
- [ ] Extension: fill only the fields that came back, and leave the user's edits alone
- [ ] Handle Ollama being offline or slow, with a clear error and a timeout
- [ ] Evaluate on a sample of real job pages before relying on it
- [ ] Later: per-site CSS selectors, suggested by the AI once and saved in the backend (`feature/selector-cache`)
- [ ] Later: hosted AI provider implementation

### Email tracking (automatic rejections)

Decisions: daily run at 22:00. Clear rejections (high confidence, one matching job) update the status automatically. Everything else goes to a review list. AI provider is Ollama (local), with hosted APIs possible later behind the same interface. Gmail account is a dedicated personal account used only for applications.

- [ ] Gmail OAuth setup: dedicated account, read-only scope, app moved to "In production" so the refresh token doesn't expire after 7 days, token stored outside git
- [ ] Migration: `email_events` table (message ID, date, classification, company, position, confidence, matched job, outcome)
- [ ] Migration: `source` column on `status_history` (`MANUAL` or `EMAIL`)
- [ ] Gmail client: fetch new messages since the last run, filtered by job-related senders, and skip message IDs already processed
- [ ] Classifier interface with an Ollama implementation (`REJECTION` or `OTHER`, company, position, confidence)
- [ ] Matching: company and position against jobs that aren't already rejected
- [ ] Auto-update rule: rejection, confidence above threshold, exactly one match
- [ ] Review queue: pending items with accept, pick a different job, or dismiss; dismissed and corrected items are not suggested again
- [ ] Review section on the list page
- [ ] Scheduled run at 22:00 (`@Scheduled` with a cron setting)
- [ ] Evaluation: first week in review-only mode, then turn on auto-update once accuracy is checked
- [ ] Optional: hosted AI provider implementation

### Hosting and security

Decided: host on the laptop, reachable from the phone via Tailscale (private network, nothing public). Public hosting is a later option.

- [ ] Install Tailscale on laptop and phone, same account
- [ ] Confirm the app loads from the phone on mobile data (`http://<tailscale-ip>:8080/`)
- [ ] Allow port 8080 for private networks in Windows Firewall
- [ ] Bind Postgres to `127.0.0.1` only in `docker-compose.yml`
- [ ] Keep the laptop awake while plugged in, so the backend stays reachable
- [x] Token authentication on all `/applications` endpoints (needed before any public hosting)
- [ ] Decide: public hosting (Oracle Always Free or Render with Neon) or stay on Tailscale
- [ ] HTTPS via reverse proxy (Caddy), needed for public hosting
- [ ] Rate limiting and locked-down error responses

### Ingestion (scraping)

- [ ] RemoteOK ingestion job
- [ ] Adzuna ingestion job
- [ ] Scheduled ingestion using the cron in `application.yaml`
- [ ] Link scraped jobs to `job_sources` and avoid duplicates with manual entries

### Quality and operations

- [ ] Tests for the status change logic and the endpoints
- [ ] Tests for the CSV parser and date parsing
- [ ] Scheduled `pg_dump` backups
- [ ] Remove the `profiles.active: local` line from `application.yaml` if not needed
- [ ] Rotate the Google service account key

### Publishing (later)

- [ ] README with setup steps and design decisions
- [ ] Demo video
- [ ] Decide between local-only and hosted
