
CREATE TABLE jobs (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dedup_key             VARCHAR(64)  NOT NULL UNIQUE,

    -- Raw values, as the first source provided them (used for display)
    title                 VARCHAR(500) NOT NULL,
    company               VARCHAR(300) NOT NULL,
    location              VARCHAR(300),

    -- Normalized values (used for matching and dedup; see PRD section 9.5)
    title_normalized      VARCHAR(500) NOT NULL,
    company_normalized    VARCHAR(300) NOT NULL,
    location_normalized   VARCHAR(300),

    description           TEXT,
    posted_at             TIMESTAMPTZ,
    first_seen_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_seen_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),   -- max of job_sources.last_seen_at
    lifecycle             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                          CHECK (lifecycle IN ('ACTIVE', 'INACTIVE')),
    application_status    VARCHAR(20)
                          CHECK (application_status IN ('SAVED', 'APPLIED', 'INTERVIEWING', 'REJECTED', 'OFFER')),
    note                  TEXT
);

CREATE INDEX idx_jobs_last_seen ON jobs (last_seen_at DESC);
CREATE INDEX idx_jobs_lifecycle ON jobs (lifecycle);
CREATE INDEX idx_jobs_application_status ON jobs (application_status);

CREATE TABLE job_sources (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    job_id          UUID         NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    source_name     VARCHAR(50)  NOT NULL CHECK (source_name IN ('REMOTEOK', 'ADZUNA')),
    source_job_id   VARCHAR(200) NOT NULL,
    source_url      VARCHAR(2000),
    last_seen_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),   -- last time this specific source listed the job
    CONSTRAINT uq_job_sources_source UNIQUE (source_name, source_job_id)
);

CREATE INDEX idx_job_sources_job ON job_sources (job_id);
CREATE INDEX idx_job_sources_last_seen ON job_sources (source_name, last_seen_at);

CREATE TABLE status_history (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    job_id      UUID        NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_status_history_job ON status_history (job_id, changed_at);

CREATE TABLE ingestion_runs (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_name   VARCHAR(50)  NOT NULL CHECK (source_name IN ('REMOTEOK', 'ADZUNA')),
    started_at    TIMESTAMPTZ  NOT NULL,
    finished_at   TIMESTAMPTZ,
    status        VARCHAR(20)  NOT NULL CHECK (status IN ('SUCCESS', 'PARTIAL', 'FAILED')),
    fetched       INT NOT NULL DEFAULT 0,
    created       INT NOT NULL DEFAULT 0,
    updated       INT NOT NULL DEFAULT 0,
    skipped       INT NOT NULL DEFAULT 0,
    error_message TEXT
);

CREATE INDEX idx_ingestion_runs_source ON ingestion_runs (source_name, started_at DESC);
