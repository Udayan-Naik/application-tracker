-- Profile and search preferences for the daily job feed (single user, single row each).

CREATE TABLE profile (
    id                   INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),   -- enforces a single row
    skills               TEXT[]      NOT NULL DEFAULT '{}',
    years_experience     INT         NOT NULL DEFAULT 0 CHECK (years_experience BETWEEN 0 AND 50),
    must_have_keywords   TEXT[]      NOT NULL DEFAULT '{}',
    excluded_keywords    TEXT[]      NOT NULL DEFAULT '{}',
    target_titles        TEXT[]      NOT NULL DEFAULT '{}',
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE search_preferences (
    id                   INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),   -- enforces a single row
    work_modes           TEXT[]      NOT NULL DEFAULT '{}'
                         CHECK (work_modes <@ ARRAY['REMOTE', 'ON_SITE', 'HYBRID']::TEXT[]),
    job_types            TEXT[]      NOT NULL DEFAULT '{}'
                         CHECK (job_types <@ ARRAY['FULL_TIME', 'CONTRACT']::TEXT[]),
    locations            TEXT[]      NOT NULL DEFAULT '{}',
    sources              TEXT[]      NOT NULL DEFAULT '{ADZUNA}'
                         CHECK (sources <@ ARRAY['ADZUNA', 'REMOTEOK']::TEXT[]),
    daily_limit          INT         NOT NULL DEFAULT 10 CHECK (daily_limit BETWEEN 1 AND 50),
    min_score            INT         NOT NULL DEFAULT 0 CHECK (min_score BETWEEN 0 AND 100),
    run_times            TEXT[]      NOT NULL DEFAULT '{07:00}'
                         CHECK (cardinality(run_times) BETWEEN 1 AND 6),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Seed the single rows. Values match the current candidate profile and the design defaults.
INSERT INTO profile (id, skills, years_experience, must_have_keywords, excluded_keywords, target_titles)
VALUES (
    1,
    ARRAY['Java', 'Spring Boot', 'PostgreSQL'],
    4,
    '{}',
    '{}',
    ARRAY['Backend Developer', 'Java Developer']
);

INSERT INTO search_preferences (id, work_modes, job_types, locations, sources)
VALUES (
    1,
    ARRAY['REMOTE', 'ON_SITE', 'HYBRID'],
    ARRAY['FULL_TIME', 'CONTRACT'],
    ARRAY['India'],
    ARRAY['ADZUNA']
);
