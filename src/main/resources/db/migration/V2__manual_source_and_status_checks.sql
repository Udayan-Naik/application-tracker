-- Entries logged from the Chrome extension are stored with source MANUAL.
ALTER TABLE job_sources DROP CONSTRAINT job_sources_source_name_check;
ALTER TABLE job_sources
    ADD CONSTRAINT job_sources_source_name_check
    CHECK (source_name IN ('REMOTEOK', 'ADZUNA', 'MANUAL'));

-- Keep status history limited to the same values as jobs.application_status.
ALTER TABLE status_history
    ADD CONSTRAINT status_history_from_status_check
    CHECK (from_status IS NULL OR from_status IN ('SAVED', 'APPLIED', 'INTERVIEWING', 'REJECTED', 'OFFER'));
ALTER TABLE status_history
    ADD CONSTRAINT status_history_to_status_check
    CHECK (to_status IN ('SAVED', 'APPLIED', 'INTERVIEWING', 'REJECTED', 'OFFER'));

-- Fields the Sheet tracks that the aggregator schema didn't have.
ALTER TABLE jobs
    ADD COLUMN experience VARCHAR(100),
    ADD COLUMN job_type   VARCHAR(20);
