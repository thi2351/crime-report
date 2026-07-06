ALTER TABLE case_events
    ADD COLUMN published_at TIMESTAMPTZ NULL;

CREATE INDEX idx_case_events_unpublished
    ON case_events (created_at)
    WHERE published_at IS NULL;
