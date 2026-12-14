# Job Application Tracker

A personal tool for tracking job applications in one place. It pulls in listings from job boards, lets you log applications from the browser with one click, and can use a local AI model to fill in job details that the page parser misses.

## What it does

- **Collects job listings** from RemoteOK and Adzuna on a schedule (every 6 hours).
- **Logs applications from your browser** through a Chrome/Brave extension.
- **Fills job details with AI** when the extension can't read a page. The model runs locally with Ollama, so job pages never leave your machine.
- **Tracks status changes** (Saved, In progress, Interviewing, Rejected, Offer). Every change is kept in a history.
- **Imports your existing spreadsheet** from CSV, so you don't start from zero.

## How it fits together

```
 Job page in browser
        │
        ▼
 Browser extension ──── token ────►  Spring Boot backend ──► PostgreSQL
  (popup, form, AI fill)               │
                                       └──► Ollama (local AI model)
```

- **Backend:** Spring Boot, Java, Spring AI for the model connection, Flyway for database migrations.
- **Database:** PostgreSQL, started with Docker Compose.
- **Extension:** plain HTML, CSS, and JavaScript. No build step.
- **AI:** Ollama with a small model (`qwen2.5:1.5b` by default).

## Requirements

- Java (the version in `pom.xml`)
- Docker, for PostgreSQL
- [Ollama](https://ollama.com), for AI fill (optional; everything else works without it)
- Chrome or Brave, for the extension

## Quick start

### 1. Start the database

```bash
docker compose up -d
```

This starts PostgreSQL on `localhost:5432`. The default database, user, and password are all `jobtracker`. Change them for anything beyond local use.

### 2. Set up Ollama (optional)

```bash
ollama pull qwen2.5:1.5b
```

Check that Ollama is running:

```bash
curl http://localhost:11434/api/tags
```

### 3. Create your API token

The extension and the backend share a secret token. Generate a random one, 32 bytes long (64 hex characters):

```bash
openssl rand -hex 32
```

No `openssl`? Use Python instead:

```bash
python3 -c "import secrets; print(secrets.token_hex(32))"
```

Copy the output. You'll set it as `API_TOKEN` for the backend (step 4) and paste it into the extension (step 6). Keep it private.

### 4. Run the backend

```bash
export API_TOKEN=<your token>
./mvnw spring-boot:run
```

The backend starts on `http://localhost:8080`. Flyway creates the database tables on first start.

Check it's up:

```bash
curl http://localhost:8080/actuator/health
```

### 5. Install the browser extension

1. Open `brave://extensions` (or `chrome://extensions`).
2. Turn on **Developer mode**.
3. Click **Load unpacked** and select the `extension/` folder.
4. Note the extension ID shown on its card. You'll need it for the next step.

### 6. Connect the extension to the backend

The backend only accepts requests from the extension's origin. Set `EXTENSION_ORIGIN` to `chrome-extension://<your-extension-id>` before starting the backend:

```bash
export API_TOKEN=<your token>
export EXTENSION_ORIGIN=chrome-extension://abcdefghijklmnopabcdefghijklmnop
./mvnw spring-boot:run
```

Then open the extension popup, expand **API token**, and paste the same token you set as `API_TOKEN`. The token is stored in the browser only.

## Using the extension

1. Open a job posting and click the extension icon.
2. The form fills in from the page. Check each field.
3. If a field is wrong or empty, click **AI fill**. It fills only the fields you haven't edited.
4. Pick a status and job type, then click **Log application**.

## Configuration

Settings come from environment variables. Each one has a default in `src/main/resources/application.yaml`.

| Variable | Default | Purpose |
|---|---|---|
| `API_TOKEN` | (dev value in config) | Token the extension sends with each request. **Set your own.** |
| `EXTENSION_ORIGIN` | `chrome-extension://REPLACE_ME` | Extension origin allowed to call the backend |
| `DB_URL` | `jdbc:postgresql://localhost:5432/jobtracker` | Database connection |
| `DB_USERNAME` / `DB_PASSWORD` | `jobtracker` / `jobtracker` | Database login |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Where Ollama is running |
| `OLLAMA_MODEL` | `qwen2.5:1.5b` | Model used for AI fill |
| `ADZUNA_APP_ID` / `ADZUNA_APP_KEY` | empty | Adzuna API credentials, needed for Adzuna listings |
| `IMPORT_APPLICATIONS_CSV` | `false` | Set to `true` for one run to import a CSV, then set it back |

Keep real tokens and API keys out of the repository. Put them in environment variables or a local `.env` file that is listed in `.gitignore`.

You can also set `API_TOKEN` directly in `application.yaml`, under `jobtracker.api-token`, in place of the environment variable. This is fine for a private local setup, but don't commit the file with a real token in it. Environment variables are the safer choice if the repository is shared or public.

## API

All endpoints except health need the header `Authorization: Bearer <API_TOKEN>`.

| Method | Path | What it does |
|---|---|---|
| `GET` | `/applications` | List all logged applications, newest first |
| `GET` | `/applications/by-url?url=...` | Find an application by its job link (404 if not found) |
| `POST` | `/applications` | Log a new application |
| `PATCH` | `/applications/{id}/status` | Change status, e.g. `{"status": "Rejected"}` |
| `POST` | `/applications/parse` | Ask the AI to extract job fields from page text. Saves nothing |
| `GET` | `/actuator/health` | Health check (no token needed) |

## Job sources

- **RemoteOK:** pulled automatically on the schedule.
- **Adzuna:** pulled automatically when `ADZUNA_APP_ID` and `ADZUNA_APP_KEY` are set.
- **Manual:** applications you log from the extension.

## Project layout

```
src/main/java/com/udayan/job_tracker/
  domain/      Core models and status values
  tracking/    Logging and updating applications
  ingestion/   Job board pulls on a schedule
  parsing/     AI extraction of job fields
  security/    API token check
  web/         REST controllers and request types
  config/      CORS and other settings
src/main/resources/
  application.yaml
  db/migration/   Flyway database migrations
extension/        Browser extension (popup, content script, background script)
docker-compose.yml
```

## Running the tests

```bash
./mvnw test
```

## Troubleshooting

- **"AI parser unavailable. Is Ollama running?"** The backend couldn't get a usable answer from the model. Check the backend log for the real cause. A `model not found` error means the name in `OLLAMA_MODEL` doesn't match `ollama list`.
- **401 from the backend.** The token in the extension doesn't match `API_TOKEN`.
- **Extension can't reach the backend.** Check that `EXTENSION_ORIGIN` matches your extension's ID, and that the backend is running on port 8080.
- **Popup says "Can't read this page".** Open a job posting. Browser pages like `chrome://` can't be read by extensions.
- **Changes to the extension don't show up.** Reload the extension in `brave://extensions`, then reload the job page.

