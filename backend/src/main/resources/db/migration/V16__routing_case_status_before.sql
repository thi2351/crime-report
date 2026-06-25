-- Story 10.12: remember case status before pending routing for accept/reject restoration

ALTER TABLE case_routing_requests
    ADD COLUMN case_status_before TEXT NOT NULL DEFAULT 'VERIFYING';

ALTER TABLE case_routing_requests
    ALTER COLUMN case_status_before DROP DEFAULT;
