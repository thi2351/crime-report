CREATE TABLE unit_notifications (
    id UUID PRIMARY KEY,
    unit_id UUID NOT NULL REFERENCES police_units(id),
    user_id UUID NOT NULL REFERENCES users(id),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    source_event_id UUID NOT NULL REFERENCES case_events(id),
    notification_type VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (source_event_id, user_id)
);

CREATE INDEX idx_unit_notifications_user_created ON unit_notifications(user_id, created_at DESC);
