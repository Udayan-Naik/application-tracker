-- Skill tags from the posting, kept so listings can be scored later without re-reading the raw row.
ALTER TABLE listings ADD COLUMN skills text[] NOT NULL DEFAULT '{}';
