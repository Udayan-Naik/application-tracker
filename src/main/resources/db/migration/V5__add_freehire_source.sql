-- freehire becomes a feed source. Extends the source_name checks added in V4.

ALTER TABLE raw_listings DROP CONSTRAINT raw_listings_source_name_check;
ALTER TABLE raw_listings
    ADD CONSTRAINT raw_listings_source_name_check
    CHECK (source_name IN ('ADZUNA', 'REMOTEOK', 'FREEHIRE'));

ALTER TABLE listing_sources DROP CONSTRAINT listing_sources_source_name_check;
ALTER TABLE listing_sources
    ADD CONSTRAINT listing_sources_source_name_check
    CHECK (source_name IN ('ADZUNA', 'REMOTEOK', 'FREEHIRE'));
