CREATE TABLE case_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    event_type TEXT NOT NULL,
    actor_kind TEXT NOT NULL CHECK (actor_kind IN ('CITIZEN', 'OFFICER', 'SYSTEM')),
    actor_user_id UUID REFERENCES users(id),
    actor_unit_id UUID REFERENCES police_units(id),
    actor_role VARCHAR(100),
    actor_label TEXT NOT NULL,
    source VARCHAR(50) NOT NULL DEFAULT 'SYSTEM',
    severity VARCHAR(30) NOT NULL DEFAULT 'INFO',
    summary TEXT NOT NULL,
    payload JSONB NOT NULL DEFAULT '{}',
    previous_state JSONB,
    new_state JSONB,
    correlation_id UUID,
    request_id VARCHAR(100),
    visibility TEXT NOT NULL DEFAULT 'INTERNAL'
        CHECK (visibility IN ('INTERNAL', 'PUBLIC')),
    is_visible_to_case_team BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_case_events_case_created_at
    ON case_events(case_id, created_at ASC);

CREATE INDEX idx_case_events_event_type ON case_events(event_type);
CREATE INDEX idx_case_events_created_at ON case_events(created_at DESC);
CREATE INDEX idx_case_events_payload_gin ON case_events USING GIN(payload);

-- Backfill from case_status_histories
INSERT INTO case_events (
    id, case_id, event_type, actor_kind, actor_user_id, actor_role, actor_label,
    source, severity, summary, payload, visibility, created_at
)
SELECT
    gen_random_uuid(),
    csh.case_id,
    CASE
        WHEN csh.from_status IS NULL AND csh.to_status = 'NEW' THEN 'CASE_SUBMITTED'
        ELSE 'STATUS_CHANGED'
    END,
    CASE WHEN csh.changed_by IS NOT NULL THEN 'OFFICER' ELSE 'CITIZEN' END,
    csh.changed_by,
    CASE WHEN csh.changed_by IS NOT NULL THEN 'OFFICER' ELSE 'CITIZEN' END,
    COALESCE(u.username, 'Người báo tin'),
    'SYSTEM',
    'INFO',
    CASE
        WHEN csh.from_status IS NULL AND csh.to_status = 'NEW' THEN 'Gửi tin báo'
        WHEN csh.from_status IS NULL THEN 'Trạng thái: ' || csh.to_status
        ELSE 'Đổi trạng thái: ' || csh.from_status || ' → ' || csh.to_status
    END,
    jsonb_build_object(
        'fromStatus', csh.from_status,
        'toStatus', csh.to_status,
        'reason', csh.reason
    ),
    CASE
        WHEN csh.from_status IS NULL AND csh.to_status = 'NEW' THEN 'PUBLIC'
        WHEN csh.from_status IS NULL THEN 'PUBLIC'
        WHEN csh.from_status = 'VERIFYING' AND csh.to_status = 'WAITING_FOR_TRANSFER' THEN 'INTERNAL'
        WHEN csh.to_status IN ('RESOLVED', 'SPAM', 'TRANSFERRED_TO_INVESTIGATION') THEN 'PUBLIC'
        WHEN csh.from_status = 'WAITING_FOR_TRANSFER' AND csh.to_status = 'VERIFYING' THEN 'INTERNAL'
        ELSE 'INTERNAL'
    END,
    csh.changed_at
FROM case_status_histories csh
LEFT JOIN users u ON u.id = csh.changed_by;

-- Backfill officer assignments from dispatch audits
INSERT INTO case_events (
    id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role, actor_label,
    source, severity, summary, payload, visibility, created_at
)
SELECT
    gen_random_uuid(),
    cda.case_id,
    'OFFICER_ASSIGNED',
    'SYSTEM',
    cda.assigned_officer_id,
    cda.assigned_unit_id,
    'SYSTEM',
    COALESCE(u.username, 'Hệ thống'),
    'SYSTEM',
    'INFO',
    'Phân công cho ' || COALESCE(u.username, 'cán bộ') ||
        COALESCE(' (' || pu.name || ')', ''),
    jsonb_build_object(
        'officerId', cda.assigned_officer_id,
        'officerUsername', u.username,
        'unitId', cda.assigned_unit_id,
        'unitName', pu.name,
        'dispatchReason', cda.reason
    ),
    'INTERNAL',
    cda.created_at
FROM case_dispatch_audits cda
LEFT JOIN users u ON u.id = cda.assigned_officer_id
LEFT JOIN police_units pu ON pu.id = cda.assigned_unit_id
WHERE cda.assigned_officer_id IS NOT NULL;

-- Backfill routing requests (initiated)
INSERT INTO case_events (
    id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role, actor_label,
    source, severity, summary, payload, visibility, created_at
)
SELECT
    gen_random_uuid(),
    crr.case_id,
    'ROUTING_REQUESTED',
    'OFFICER',
    crr.initiated_by_user_id,
    crr.from_unit_id,
    'OFFICER',
    COALESCE(initiator.username, 'Cán bộ'),
    'SYSTEM',
    'INFO',
    CASE crr.routing_type
        WHEN 'ESCALATE' THEN 'Yêu cầu chuyển cấp → ' || COALESCE(to_unit.name, 'đơn vị đích')
        ELSE 'Yêu cầu chuyển đơn vị → ' || COALESCE(to_unit.name, 'đơn vị đích')
    END,
    jsonb_build_object(
        'routingType', crr.routing_type,
        'fromUnitId', crr.from_unit_id,
        'fromUnitName', from_unit.name,
        'toUnitId', crr.to_unit_id,
        'toUnitName', to_unit.name,
        'reason', crr.reason
    ),
    'INTERNAL',
    crr.created_at
FROM case_routing_requests crr
LEFT JOIN users initiator ON initiator.id = crr.initiated_by_user_id
LEFT JOIN police_units from_unit ON from_unit.id = crr.from_unit_id
LEFT JOIN police_units to_unit ON to_unit.id = crr.to_unit_id;

-- Backfill routing accepted
INSERT INTO case_events (
    id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role, actor_label,
    source, severity, summary, payload, visibility, created_at
)
SELECT
    gen_random_uuid(),
    crr.case_id,
    'ROUTING_ACCEPTED',
    'OFFICER',
    crr.resolved_by_user_id,
    crr.to_unit_id,
    'OFFICER',
    COALESCE(resolver.username, 'Cán bộ'),
    'SYSTEM',
    'INFO',
    CASE crr.routing_type
        WHEN 'ESCALATE' THEN 'Chấp nhận chuyển cấp'
        ELSE 'Chấp nhận chuyển đơn vị'
    END,
    jsonb_build_object(
        'routingType', crr.routing_type,
        'fromUnitId', crr.from_unit_id,
        'fromUnitName', from_unit.name,
        'toUnitId', crr.to_unit_id,
        'toUnitName', to_unit.name
    ),
    'INTERNAL',
    crr.resolved_at
FROM case_routing_requests crr
LEFT JOIN users resolver ON resolver.id = crr.resolved_by_user_id
LEFT JOIN police_units from_unit ON from_unit.id = crr.from_unit_id
LEFT JOIN police_units to_unit ON to_unit.id = crr.to_unit_id
WHERE crr.status = 'ACCEPTED' AND crr.resolved_at IS NOT NULL;

-- Backfill routing rejected
INSERT INTO case_events (
    id, case_id, event_type, actor_kind, actor_user_id, actor_unit_id, actor_role, actor_label,
    source, severity, summary, payload, visibility, created_at
)
SELECT
    gen_random_uuid(),
    crr.case_id,
    'ROUTING_REJECTED',
    'OFFICER',
    crr.resolved_by_user_id,
    crr.from_unit_id,
    'OFFICER',
    COALESCE(resolver.username, 'Cán bộ'),
    'SYSTEM',
    'INFO',
    CASE crr.routing_type
        WHEN 'ESCALATE' THEN 'Từ chối chuyển cấp'
        ELSE 'Từ chối chuyển đơn vị'
    END,
    jsonb_build_object(
        'routingType', crr.routing_type,
        'fromUnitId', crr.from_unit_id,
        'fromUnitName', from_unit.name,
        'toUnitId', crr.to_unit_id,
        'toUnitName', to_unit.name,
        'reason', crr.resolved_reason
    ),
    'INTERNAL',
    crr.resolved_at
FROM case_routing_requests crr
LEFT JOIN users resolver ON resolver.id = crr.resolved_by_user_id
LEFT JOIN police_units from_unit ON from_unit.id = crr.from_unit_id
LEFT JOIN police_units to_unit ON to_unit.id = crr.to_unit_id
WHERE crr.status = 'REJECTED' AND crr.resolved_at IS NOT NULL;
