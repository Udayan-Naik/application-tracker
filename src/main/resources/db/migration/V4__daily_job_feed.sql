-- Daily job feed: staging table for fetched results, plus scored listings awaiting review.

-- Step 1 (fetch) writes here. Step 2 (process) reads NEW rows and marks them PROCESSED or FAILED.
CREATE TABLE raw_listings (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_name     VARCHAR(50)  NOT NULL CHECK (source_name IN ('ADZUNA', 'REMOTEOK')),
    source_job_id   VARCHAR(200) NOT NULL,
    raw_json        JSONB        NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'NEW'
                    CHECK (status IN ('NEW', 'PROCESSED', 'FAILED')),
    attempts        INT          NOT NULL DEFAULT 0,
    last_error      TEXT,
    fetched_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    processed_at    TIMESTAMPTZ,
    CONSTRAINT uq_raw_listings_source UNIQUE (source_name, source_job_id)
);

-- Partial index keeps the "next batch to process" query fast as the table grows.
CREATE INDEX idx_raw_listings_pending ON raw_listings (fetched_at) WHERE status = 'NEW';

-- One row per unique job after dedup. Unreviewed listings live here, not in jobs.
CREATE TABLE listings (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dedup_key               VARCHAR(64)  NOT NULL UNIQUE,

    title                   VARCHAR(500) NOT NULL,
    company                 VARCHAR(300) NOT NULL,
    location                VARCHAR(300),
    work_mode               VARCHAR(20)  CHECK (work_mode IN ('REMOTE', 'ON_SITE', 'HYBRID')),
    job_type                VARCHAR(20)  CHECK (job_type IN ('FULL_TIME', 'CONTRACT')),
    required_experience_min INT,
    description_snippet     TEXT,
    url                     VARCHAR(2000) NOT NULL,
    posted_at               TIMESTAMPTZ,

    score                   INT          NOT NULL DEFAULT 0 CHECK (score BETWEEN 0 AND 100),
    score_details           JSONB,

    status                  VARCHAR(20)  NOT NULL DEFAULT 'NEW'
                            CHECK (status IN ('NEW', 'SHOWN', 'APPLIED', 'DISMISSED', 'SAVED')),
    shown_on                DATE,
    first_seen_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- Set when the user applies from the Today view. Links the listing to its row in the tracker.
    applied_job_id          UUID REFERENCES jobs (id) ON DELETE SET NULL
);

CREATE INDEX idx_listings_today ON listings (shown_on, score DESC);
CREATE INDEX idx_listings_status ON listings (status);

-- Every source that returned a listing. Duplicates across sources share one listing row.
CREATE TABLE listing_sources (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id      UUID         NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    source_name     VARCHAR(50)  NOT NULL CHECK (source_name IN ('ADZUNA', 'REMOTEOK')),
    source_job_id   VARCHAR(200) NOT NULL,
    source_url      VARCHAR(2000),
    last_seen_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_listing_sources_source UNIQUE (source_name, source_job_id)
);

CREATE INDEX idx_listing_sources_listing ON listing_sources (listing_id);
