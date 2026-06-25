-- Story 10.12: optional reason when target officer rejects routing request

ALTER TABLE case_routing_requests
    ADD COLUMN resolved_reason TEXT;
