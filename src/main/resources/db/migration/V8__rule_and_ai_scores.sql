-- Two-stage scoring. rule_score is recomputed on every refresh (no API cost).
-- ai_score, ai_reason and ai_model are set once per listing, for the top-ranked shortlist only.
-- score is the final ranking value: the blend when an AI score exists, otherwise the rule score.
ALTER TABLE listings ADD COLUMN rule_score integer NOT NULL DEFAULT 0;
ALTER TABLE listings ADD COLUMN ai_score integer;
ALTER TABLE listings ADD COLUMN ai_reason text;
ALTER TABLE listings ADD COLUMN ai_model text;
