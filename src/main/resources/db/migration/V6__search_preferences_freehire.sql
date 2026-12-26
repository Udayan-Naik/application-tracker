-- freehire was missing from the search_preferences sources check, which V3 created before freehire existed.

ALTER TABLE search_preferences DROP CONSTRAINT search_preferences_sources_check;
ALTER TABLE search_preferences
    ADD CONSTRAINT search_preferences_sources_check
    CHECK (sources <@ ARRAY['ADZUNA', 'REMOTEOK', 'FREEHIRE']::TEXT[]);

-- New rows default to freehire, the only source in use.
ALTER TABLE search_preferences ALTER COLUMN sources SET DEFAULT '{FREEHIRE}';
