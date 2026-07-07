-- Grafana demo seed for local PostgreSQL.
-- Prerequisites: Flyway through V5 (demo roster) and V23 (urgency_answers).
-- Usage: SELECT seed_grafana_demo();  — or via infra/scripts/seed-grafana-demo.ps1

CREATE OR REPLACE FUNCTION grf_calc_urgency(
    p_category_idx INT,
    p_weapon BOOLEAN,
    p_happening BOOLEAN,
    p_injured BOOLEAN
)
RETURNS TABLE (score INT, level TEXT)
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
    v_base INT;
    v_score INT;
BEGIN
    v_base := CASE p_category_idx
        WHEN 0 THEN 15  -- SOCIAL_ORDER
        WHEN 1 THEN 35  -- DRUGS
        WHEN 2 THEN 0   -- ECONOMIC
        WHEN 3 THEN 15  -- CYBER
        ELSE 15
    END;
    v_score := v_base
        + CASE WHEN p_weapon THEN 40 ELSE 0 END
        + CASE WHEN p_happening THEN 30 ELSE 0 END
        + CASE WHEN p_injured THEN 30 ELSE 0 END;

    score := v_score;
    level := CASE
        WHEN v_score >= 80 THEN 'CRITICAL'
        WHEN v_score >= 50 THEN 'HIGH'
        WHEN v_score >= 25 THEN 'MEDIUM'
        ELSE 'LOW'
    END;
    RETURN NEXT;
END;
$$;

-- Evenly spaced timestamp in [start, end] for smooth Grafana trends (seq is 1-based).
CREATE OR REPLACE FUNCTION grf_even_time_in_window(
    p_start TIMESTAMPTZ,
    p_end TIMESTAMPTZ,
    p_seq INT,
    p_total INT
)
RETURNS TIMESTAMPTZ
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT p_start
        + (p_end - p_start)
        * ((GREATEST(p_seq, 1) - 1)::DOUBLE PRECISION / GREATEST(p_total - 1, 1));
$$;

-- Snap toward business-hour peaks (morning/evening) for readable hourly charts.
CREATE OR REPLACE FUNCTION grf_business_hour_time(
    p_base TIMESTAMPTZ,
    p_jitter_minutes INT DEFAULT 45
)
RETURNS TIMESTAMPTZ
LANGUAGE plpgsql
VOLATILE
AS $$
DECLARE
    v_local TIMESTAMP;
    v_hour INT;
    v_minute INT;
    v_peak INT;
BEGIN
    v_peak := CASE
        WHEN random() < 0.30 THEN 9 + floor(random() * 3)::INT   -- 09-11
        WHEN random() < 0.60 THEN 17 + floor(random() * 4)::INT  -- 17-20
        WHEN random() < 0.80 THEN 13 + floor(random() * 4)::INT  -- 13-16
        ELSE 7 + floor(random() * 2)::INT                         -- 07-08
    END;
    v_minute := GREATEST(
        0,
        LEAST(59, floor(random() * 60)::INT + (floor(random() * (p_jitter_minutes * 2 + 1))::INT - p_jitter_minutes))
    );
    v_local := (p_base AT TIME ZONE 'Asia/Ho_Chi_Minh')::DATE::TIMESTAMP
        + make_interval(hours => v_peak, mins => v_minute);
    RETURN v_local AT TIME ZONE 'Asia/Ho_Chi_Minh';
END;
$$;

-- Uniform disk scatter around ward centroid (~3-4 km when p_radius_deg is 0.027-0.036).
CREATE OR REPLACE FUNCTION grf_jitter_point(
    p_lon DOUBLE PRECISION,
    p_lat DOUBLE PRECISION,
    p_radius_deg DOUBLE PRECISION DEFAULT 0.032
)
RETURNS geography
LANGUAGE sql
VOLATILE
AS $$
    SELECT ST_SetSRID(
        ST_MakePoint(
            p_lon + cos(random() * 2 * pi()) * sqrt(random()) * p_radius_deg,
            p_lat + sin(random() * 2 * pi()) * sqrt(random()) * p_radius_deg
        ),
        4326
    )::geography;
$$;

-- Status mix depends on case age vs anchor: old cases are closed; open backlog only near anchor.
CREATE OR REPLACE FUNCTION grf_pick_case_status(
    p_reported_at TIMESTAMPTZ,
    p_anchor TIMESTAMPTZ,
    p_rand DOUBLE PRECISION DEFAULT random()
)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
    v_age_hours DOUBLE PRECISION;
BEGIN
    v_age_hours := GREATEST(
        EXTRACT(EPOCH FROM (p_anchor - p_reported_at)) / 3600.0,
        0
    );

    IF v_age_hours > 168 THEN
        -- Older than 7 days: essentially all closed.
        RETURN CASE
            WHEN p_rand < 0.93 THEN 'RESOLVED'
            WHEN p_rand < 0.98 THEN 'TRANSFERRED_TO_INVESTIGATION'
            ELSE 'VERIFYING'
        END;
    ELSIF v_age_hours > 72 THEN
        RETURN CASE
            WHEN p_rand < 0.01 THEN 'NEW'
            WHEN p_rand < 0.11 THEN 'VERIFYING'
            WHEN p_rand < 0.93 THEN 'RESOLVED'
            ELSE 'TRANSFERRED_TO_INVESTIGATION'
        END;
    ELSIF v_age_hours > 24 THEN
        RETURN CASE
            WHEN p_rand < 0.05 THEN 'NEW'
            WHEN p_rand < 0.25 THEN 'VERIFYING'
            WHEN p_rand < 0.93 THEN 'RESOLVED'
            ELSE 'TRANSFERRED_TO_INVESTIGATION'
        END;
    ELSIF v_age_hours > 6 THEN
        RETURN CASE
            WHEN p_rand < 0.12 THEN 'NEW'
            WHEN p_rand < 0.35 THEN 'VERIFYING'
            WHEN p_rand < 0.90 THEN 'RESOLVED'
            ELSE 'TRANSFERRED_TO_INVESTIGATION'
        END;
    END IF;

    -- Last ~6 hours: still in intake / triage.
    RETURN CASE
        WHEN p_rand < 0.28 THEN 'NEW'
        WHEN p_rand < 0.52 THEN 'VERIFYING'
        WHEN p_rand < 0.88 THEN 'RESOLVED'
        ELSE 'TRANSFERRED_TO_INVESTIGATION'
    END;
END;
$$;

-- One workflow step: writes the matching case_events row.
CREATE OR REPLACE FUNCTION grf_insert_status_transition(
    p_case_id UUID,
    p_from_status TEXT,
    p_to_status TEXT,
    p_changed_at TIMESTAMPTZ,
    p_changed_by UUID DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
AS $$
DECLARE
    v_event_type TEXT;
    v_summary TEXT;
    v_visibility TEXT;
    v_actor_kind TEXT;
    v_actor_role TEXT;
BEGIN
    -- case_status_histories was dropped in V27 (schema_cleanup_phase1) — case_events is now the
    -- sole source of truth for status transitions, so only that table gets written below.
    IF p_from_status IS NULL AND p_to_status = 'NEW' THEN
        v_event_type := 'CASE_SUBMITTED';
        v_summary := 'Gửi tin báo';
        v_visibility := 'PUBLIC';
        v_actor_kind := 'CITIZEN';
        v_actor_role := 'CITIZEN';
    ELSE
        v_event_type := 'STATUS_CHANGED';
        v_summary := 'Đổi trạng thái: ' || COALESCE(p_from_status, '?') || ' → ' || p_to_status;
        v_visibility := CASE
            WHEN p_to_status IN ('RESOLVED', 'TRANSFERRED_TO_INVESTIGATION', 'SPAM') THEN 'PUBLIC'
            ELSE 'INTERNAL'
        END;
        v_actor_kind := CASE WHEN p_changed_by IS NOT NULL THEN 'OFFICER' ELSE 'SYSTEM' END;
        v_actor_role := CASE WHEN p_changed_by IS NOT NULL THEN 'OFFICER' ELSE 'SYSTEM' END;
    END IF;

    -- published_at = p_changed_at (not NULL): this is backfilled historical data, not a live
    -- action, so it must never be picked up by CaseEventOutboxRelay's `WHERE published_at IS NULL`
    -- poll — otherwise the relay floods every connected officer's live-notifications SSE stream
    -- with months of "past" events (50/sec) the moment this seed runs.
    INSERT INTO case_events (
        id, case_id, event_type, actor_kind, actor_user_id, actor_role, actor_label,
        source, severity, summary, payload, visibility, created_at, published_at
    ) VALUES (
        gen_random_uuid(),
        p_case_id,
        v_event_type,
        v_actor_kind,
        p_changed_by,
        v_actor_role,
        COALESCE(
            (SELECT username FROM users WHERE id = p_changed_by),
            CASE WHEN v_actor_kind = 'CITIZEN' THEN 'Người báo tin' ELSE 'Hệ thống' END
        ),
        'SYSTEM',
        'INFO',
        v_summary,
        jsonb_build_object(
            'fromStatus', p_from_status,
            'toStatus', p_to_status,
            'reason', 'Grafana demo seed'
        ),
        v_visibility,
        p_changed_at,
        p_changed_at
    );
END;
$$;

-- Full intake → current status path aligned with report_cases.status.
-- RESOLVED: ~68% VERIFYING→RESOLVED (ward); ~32% VERIFYING→TRANSFERRED→RESOLVED.
-- TRANSFERRED_TO_INVESTIGATION: open pipeline, stops at transfer.
-- Transition gaps are hours/days (fraction of reported_at→anchor window), not minutes.
CREATE OR REPLACE FUNCTION grf_seed_case_lifecycle(
    p_case_id UUID,
    p_final_status TEXT,
    p_reported_at TIMESTAMPTZ,
    p_anchor TIMESTAMPTZ,
    p_officer UUID DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
AS $$
DECLARE
    t_new TIMESTAMPTZ;
    t_verifying TIMESTAMPTZ;
    t_transferred TIMESTAMPTZ;
    t_final TIMESTAMPTZ;
    v_total_span INTERVAL;
    v_remain INTERVAL;
    v_remain2 INTERVAL;
    v_frac DOUBLE PRECISION;
    v_via_investigation BOOLEAN;
BEGIN
    t_new := p_reported_at;
    IF t_new >= p_anchor THEN
        t_new := p_anchor - INTERVAL '6 hours';
    END IF;

    IF p_final_status = 'NEW' THEN
        PERFORM grf_insert_status_transition(p_case_id, NULL, 'NEW', t_new, NULL);
        RETURN;
    END IF;

    PERFORM grf_insert_status_transition(p_case_id, NULL, 'NEW', t_new, NULL);

    v_total_span := GREATEST(p_anchor - t_new, INTERVAL '12 hours');
    v_frac := 0.05 + random() * 0.30;
    t_verifying := t_new + GREATEST(v_total_span * v_frac, INTERVAL '2 hours');
    IF t_verifying >= p_anchor - INTERVAL '3 hours' THEN
        t_verifying := t_new + v_total_span * 0.25;
    END IF;
    IF t_verifying <= t_new THEN
        t_verifying := t_new + INTERVAL '2 hours';
    END IF;

    IF p_final_status = 'VERIFYING' THEN
        PERFORM grf_insert_status_transition(p_case_id, 'NEW', 'VERIFYING', t_verifying, p_officer);
        RETURN;
    END IF;

    PERFORM grf_insert_status_transition(p_case_id, 'NEW', 'VERIFYING', t_verifying, p_officer);

    v_remain := GREATEST(p_anchor - t_verifying, INTERVAL '6 hours');

    IF p_final_status = 'RESOLVED' THEN
        v_via_investigation := random() < 0.32;

        IF v_via_investigation THEN
            v_frac := 0.12 + random() * 0.28;
            t_transferred := t_verifying + GREATEST(
                v_remain * v_frac,
                INTERVAL '6 hours' + make_interval(hours => floor(random() * 36)::INT)
            );
            IF t_transferred >= p_anchor - INTERVAL '4 hours' THEN
                t_transferred := t_verifying + v_remain * 0.20;
            END IF;
            IF t_transferred <= t_verifying THEN
                t_transferred := t_verifying + INTERVAL '6 hours';
            END IF;

            PERFORM grf_insert_status_transition(
                p_case_id, 'VERIFYING', 'TRANSFERRED_TO_INVESTIGATION', t_transferred, p_officer
            );

            v_remain2 := GREATEST(p_anchor - t_transferred, INTERVAL '6 hours');
            v_frac := 0.35 + random() * 0.45;
            t_final := t_transferred + GREATEST(
                v_remain2 * v_frac,
                INTERVAL '2 days' + make_interval(hours => floor(random() * 96)::INT)
            );
            IF t_final >= p_anchor THEN
                t_final := p_anchor - INTERVAL '2 hours';
            END IF;
            IF t_final <= t_transferred THEN
                t_final := t_transferred + GREATEST(v_remain2 * 0.5, INTERVAL '1 day');
            END IF;
            IF t_final >= p_anchor THEN
                t_final := p_anchor - INTERVAL '1 hour';
            END IF;

            PERFORM grf_insert_status_transition(
                p_case_id, 'TRANSFERRED_TO_INVESTIGATION', 'RESOLVED', t_final, p_officer
            );
            RETURN;
        END IF;

        v_frac := 0.40 + random() * 0.50;
        t_final := t_verifying + GREATEST(
            v_remain * v_frac,
            INTERVAL '1 day' + make_interval(hours => floor(random() * 48)::INT)
        );
        IF t_final >= p_anchor THEN
            t_final := p_anchor - INTERVAL '2 hours';
        END IF;
        IF t_final <= t_verifying THEN
            t_final := t_verifying + GREATEST(v_remain * 0.5, INTERVAL '6 hours');
        END IF;
        IF t_final >= p_anchor THEN
            t_final := p_anchor - INTERVAL '1 hour';
        END IF;

        PERFORM grf_insert_status_transition(
            p_case_id, 'VERIFYING', 'RESOLVED', t_final, p_officer
        );
        RETURN;
    END IF;

    -- Open pipeline: still at TRANSFERRED_TO_INVESTIGATION.
    v_frac := 0.30 + random() * 0.55;
    t_final := t_verifying + GREATEST(
        v_remain * v_frac,
        INTERVAL '12 hours' + make_interval(hours => floor(random() * 72)::INT)
    );
    IF t_final >= p_anchor THEN
        t_final := p_anchor - INTERVAL '2 hours';
    END IF;
    IF t_final <= t_verifying THEN
        t_final := t_verifying + GREATEST(v_remain * 0.5, INTERVAL '6 hours');
    END IF;
    IF t_final >= p_anchor THEN
        t_final := p_anchor - INTERVAL '1 hour';
    END IF;

    PERFORM grf_insert_status_transition(
        p_case_id, 'VERIFYING', 'TRANSFERRED_TO_INVESTIGATION', t_final, p_officer
    );
END;
$$;

CREATE OR REPLACE FUNCTION seed_grafana_demo(
    anchor_date TIMESTAMPTZ DEFAULT (now() - INTERVAL '1 hour'),
    reset_existing BOOLEAN DEFAULT TRUE
)
RETURNS TABLE (metric TEXT, value BIGINT)
LANGUAGE plpgsql
AS $$
DECLARE
    v_shift_prefix CONSTANT UUID := 'e0000002-0000-4000-8000-000000000001';
    v_category_ids UUID[] := ARRAY[
        'e0000001-0000-4000-8000-000000000001'::UUID,
        'e0000001-0000-4000-8000-000000000002'::UUID,
        'e0000001-0000-4000-8000-000000000003'::UUID,
        'e0000001-0000-4000-8000-000000000004'::UUID
    ];
    v_ward_codes TEXT[] := ARRAY['7948', '2572', '7692', '524'];
    v_unit_ids UUID[] := ARRAY[
        'f0000001-0000-4000-8000-000000000001'::UUID,
        'f0000001-0000-4000-8000-000000000003'::UUID,
        'f0000001-0000-4000-8000-000000000004'::UUID,
        'f0000001-0000-4000-8000-000000000005'::UUID
    ];
    v_ward_lons DOUBLE PRECISION[] := ARRAY[106.6979, 106.6880, 106.6950, 106.7050];
    v_ward_lats DOUBLE PRECISION[] := ARRAY[10.7720, 10.7750, 10.7780, 10.7620];
    v_duty_officers UUID[] := ARRAY[
        'b0000001-0000-4000-8000-000000000002'::UUID,
        'b0000001-0000-4000-8000-000000000005'::UUID,
        'b0000001-0000-4000-8000-000000000014'::UUID,
        'b0000001-0000-4000-8000-000000000015'::UUID,
        'b0000001-0000-4000-8000-00000000000a'::UUID
    ];
    v_investigators UUID[] := ARRAY[
        'b0000001-0000-4000-8000-000000000003'::UUID,
        'b0000001-0000-4000-8000-00000000001a'::UUID,
        'b0000001-0000-4000-8000-00000000001c'::UUID,
        'b0000001-0000-4000-8000-00000000001e'::UUID
    ];

    v_shift_counter BIGINT := 0;
    v_case_counter BIGINT := 0;
    v_month_start TIMESTAMPTZ;
    v_month_end TIMESTAMPTZ;
    v_month TIMESTAMPTZ;
    v_ward_idx INT;
    v_role TEXT;
    v_officer UUID;
    v_shift_id UUID;
    v_shift_starts TIMESTAMPTZ;
    v_shift_ends TIMESTAMPTZ;
    v_slot INT;

    v_month_num INT;
    v_cases_in_month INT;
    v_i INT;
    v_reported_at TIMESTAMPTZ;
    v_case_id UUID;
    v_case_code TEXT;
    v_category_idx INT;
    v_weapon BOOLEAN;
    v_happening BOOLEAN;
    v_injured BOOLEAN;
    v_score INT;
    v_level TEXT;
    v_status TEXT;
    v_rand DOUBLE PRECISION;
    v_seq INT;
    v_officer_idx INT;
    v_duty_officer UUID;
    v_anchor_day TIMESTAMPTZ;
    v_period_start TIMESTAMPTZ;
    v_anchor_local DATE;
    v_period_local DATE;
    v_day_local DATE;
    v_recent_shifts CONSTANT INT := 300;
    v_day_start TIMESTAMPTZ;
    v_day_end TIMESTAMPTZ;
    v_shift_hours INT;
    v_day_idx INT;
    v_case_in_day INT;
    v_cases_this_day INT;
BEGIN
    PERFORM setseed(0.424242);

    IF reset_existing THEN
        DELETE FROM case_closure_attachments
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM case_closure_results
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM case_note_versions
        WHERE note_id IN (
            SELECT cn.id
            FROM case_notes cn
            JOIN report_cases rc ON rc.id = cn.case_id
            WHERE rc.case_code LIKE 'GRF-%'
        );
        DELETE FROM case_notes
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM evidence_files
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM case_events
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM case_assignments
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM case_dispatch_audits
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM case_routing_requests
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM reporter_identity_access_log
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM citizen_case_links
        WHERE case_id IN (SELECT id FROM report_cases WHERE case_code LIKE 'GRF-%');
        DELETE FROM report_cases WHERE case_code LIKE 'GRF-%';
        DELETE FROM duty_shifts WHERE id >= v_shift_prefix;
    END IF;

    -- Historical duty shifts: monthly blocks per ward (2024-01 through 2026-06).
    v_month := TIMESTAMPTZ '2024-01-01 00:00:00+07';
    WHILE v_month < TIMESTAMPTZ '2026-07-01 00:00:00+07' LOOP
        v_month_start := v_month;
        v_month_end := v_month + INTERVAL '1 month';

        FOR v_ward_idx IN 1..4 LOOP
            FOR v_slot IN 0..1 LOOP
                v_shift_counter := v_shift_counter + 1;
                v_shift_id := ('e0000002-0000-4000-8000-' || lpad(to_hex(v_shift_counter), 12, '0'))::UUID;

                IF v_slot = 0 THEN
                    v_role := 'DUTY_OFFICER';
                    v_officer_idx := 1 + ((v_shift_counter + v_ward_idx - 1) % 2);
                    IF v_ward_idx = 1 THEN
                        v_officer := v_duty_officers[v_officer_idx];
                    ELSIF v_ward_idx = 2 THEN
                        v_officer := v_duty_officers[3];
                    ELSIF v_ward_idx = 3 THEN
                        v_officer := v_duty_officers[4];
                    ELSE
                        v_officer := v_duty_officers[5];
                    END IF;
                ELSE
                    v_role := 'INVESTIGATOR';
                    v_officer := v_investigators[v_ward_idx];
                END IF;

                v_shift_starts := v_month_start + make_interval(hours => v_slot * 8 + 6);
                v_shift_ends := v_month_end;

                IF EXISTS (
                    SELECT 1
                    FROM duty_shifts existing
                    WHERE existing.user_id = v_officer
                      AND existing.starts_at < v_shift_ends
                      AND existing.ends_at > v_shift_starts
                ) THEN
                    CONTINUE;
                END IF;

                INSERT INTO duty_shifts (
                    id, user_id, unit_id, role_on_duty, province_code, ward_code,
                    starts_at, ends_at, created_at
                ) VALUES (
                    v_shift_id,
                    v_officer,
                    v_unit_ids[v_ward_idx],
                    v_role,
                    '12',
                    v_ward_codes[v_ward_idx],
                    v_shift_starts,
                    v_shift_ends,
                    CURRENT_TIMESTAMP
                );
            END LOOP;
        END LOOP;

        v_month := v_month + INTERVAL '1 month';
    END LOOP;

    -- Helper: insert one case row.
    -- 2024 profile
    v_seq := 0;
    FOR v_month_num IN 1..12 LOOP
            v_cases_in_month := 20;
            FOR v_i IN 1..v_cases_in_month LOOP
                v_seq := v_seq + 1;
                v_case_counter := v_case_counter + 1;
                v_case_id := gen_random_uuid();
                v_case_code := format('GRF-%s-%s', 2024, lpad(v_seq::TEXT, 6, '0'));
                v_month_start := make_timestamptz(2024, v_month_num, 1, 0, 0, 0, '+07');
                v_month_end := v_month_start + INTERVAL '1 month' - INTERVAL '1 second';
                v_reported_at := grf_even_time_in_window(v_month_start, v_month_end, v_i, v_cases_in_month);
                v_rand := random();
                v_category_idx := CASE WHEN v_rand < 0.6 THEN 0 WHEN v_rand < 0.9 THEN 2 ELSE 0 END;
                v_weapon := random() < 0.05;
                v_happening := random() < 0.08;
                v_injured := random() < 0.06;
                SELECT s.score, s.level INTO v_score, v_level
                FROM grf_calc_urgency(v_category_idx, v_weapon, v_happening, v_injured) s;
                v_status := grf_pick_case_status(v_reported_at, anchor_date, random());
                v_ward_idx := 1 + floor(random() * 4)::INT;
                v_duty_officer := CASE v_ward_idx
                    WHEN 1 THEN v_duty_officers[1 + (v_seq % 2)]
                    WHEN 2 THEN v_duty_officers[3]
                    WHEN 3 THEN v_duty_officers[4]
                    ELSE v_duty_officers[5]
                END;

                INSERT INTO report_cases (
                    id, case_code, category_id, description, occurred_at, reported_at, status,
                    has_weapon, is_happening_now, has_injured_people,
                    urgency_score, urgency_level, urgency_status, urgency_answers,
                    province_code, ward_code, address_text, incident_location,
                    handling_unit_id, receiving_unit_id,
                    auto_assigned, version, created_at, updated_at
                ) VALUES (
                    v_case_id,
                    v_case_code,
                    v_category_ids[v_category_idx + 1],
                    format('Grafana seed case %s — TP.HCM %s', v_case_code, v_ward_codes[v_ward_idx]),
                    v_reported_at - (random() * INTERVAL '2 hours'),
                    v_reported_at,
                    v_status,
                    v_weapon,
                    v_happening,
                    v_injured,
                    v_score,
                    v_level,
                    'Preliminary',
                    jsonb_build_object(
                        'HAS_WEAPON', v_weapon,
                        'IS_HAPPENING_NOW', v_happening,
                        'HAS_INJURED_PEOPLE', v_injured
                    ),
                    '12',
                    v_ward_codes[v_ward_idx],
                    format('Địa chỉ demo, phường %s, TP.HCM', v_ward_codes[v_ward_idx]),
                    grf_jitter_point(
                        v_ward_lons[v_ward_idx],
                        v_ward_lats[v_ward_idx],
                        0.027 + random() * 0.009
                    ),
                    v_unit_ids[v_ward_idx],
                    v_unit_ids[v_ward_idx],
                    FALSE,
                    1,
                    v_reported_at,
                    v_reported_at
                );
                -- primary_officer_id was dropped from report_cases in V27; case_assignments is
                -- now the sole source of truth the app reads (see ReportCaseJdbcRepository joins).
                INSERT INTO case_assignments (case_id, user_id, assignment_role, added_by_user_id, created_at)
                VALUES (v_case_id, v_duty_officer, 'PRIMARY', v_duty_officer, v_reported_at);
                PERFORM grf_seed_case_lifecycle(
                    v_case_id, v_status, v_reported_at, anchor_date, v_duty_officer
                );
            END LOOP;
    END LOOP;

    -- 2025 profile
    v_seq := 0;
    FOR v_month_num IN 1..12 LOOP
        v_cases_in_month := 30;
        FOR v_i IN 1..v_cases_in_month LOOP
            v_seq := v_seq + 1;
            v_case_counter := v_case_counter + 1;
            v_case_id := gen_random_uuid();
            v_case_code := format('GRF-%s-%s', 2025, lpad(v_seq::TEXT, 6, '0'));
            v_month_start := make_timestamptz(2025, v_month_num, 1, 0, 0, 0, '+07');
            v_month_end := v_month_start + INTERVAL '1 month' - INTERVAL '1 second';
            v_reported_at := grf_even_time_in_window(v_month_start, v_month_end, v_i, v_cases_in_month);
            v_category_idx := floor(random() * 4)::INT;
            v_weapon := random() < 0.12;
            v_happening := random() < 0.15;
            v_injured := random() < 0.12;
            SELECT s.score, s.level INTO v_score, v_level
            FROM grf_calc_urgency(v_category_idx, v_weapon, v_happening, v_injured) s;
            v_status := grf_pick_case_status(v_reported_at, anchor_date, random());
            v_ward_idx := 1 + floor(random() * 4)::INT;
            v_duty_officer := CASE v_ward_idx
                WHEN 1 THEN v_duty_officers[1 + (v_seq % 2)]
                WHEN 2 THEN v_duty_officers[3]
                WHEN 3 THEN v_duty_officers[4]
                ELSE v_duty_officers[5]
            END;

            INSERT INTO report_cases (
                id, case_code, category_id, description, occurred_at, reported_at, status,
                has_weapon, is_happening_now, has_injured_people,
                urgency_score, urgency_level, urgency_status, urgency_answers,
                province_code, ward_code, address_text, incident_location,
                handling_unit_id, receiving_unit_id,
                auto_assigned, version, created_at, updated_at
            ) VALUES (
                v_case_id,
                v_case_code,
                v_category_ids[v_category_idx + 1],
                format('Grafana seed case %s — TP.HCM %s', v_case_code, v_ward_codes[v_ward_idx]),
                v_reported_at - (random() * INTERVAL '3 hours'),
                v_reported_at,
                v_status,
                v_weapon,
                v_happening,
                v_injured,
                v_score,
                v_level,
                'Preliminary',
                jsonb_build_object(
                    'HAS_WEAPON', v_weapon,
                    'IS_HAPPENING_NOW', v_happening,
                    'HAS_INJURED_PEOPLE', v_injured
                ),
                '12',
                v_ward_codes[v_ward_idx],
                format('Địa chỉ demo, phường %s, TP.HCM', v_ward_codes[v_ward_idx]),
                grf_jitter_point(
                    v_ward_lons[v_ward_idx],
                    v_ward_lats[v_ward_idx],
                    0.027 + random() * 0.009
                ),
                v_unit_ids[v_ward_idx],
                v_unit_ids[v_ward_idx],
                FALSE,
                1,
                v_reported_at,
                v_reported_at
            );
            INSERT INTO case_assignments (case_id, user_id, assignment_role, added_by_user_id, created_at)
            VALUES (v_case_id, v_duty_officer, 'PRIMARY', v_duty_officer, v_reported_at);
            PERFORM grf_seed_case_lifecycle(
                v_case_id, v_status, v_reported_at, anchor_date, v_duty_officer
            );
        END LOOP;
    END LOOP;

    -- Reset seq for 2026 numbering
    v_seq := 0;

    v_anchor_local := (anchor_date AT TIME ZONE 'Asia/Ho_Chi_Minh')::DATE;
    -- Previous calendar month day 1 → anchor (Jun 1..Jul 2 when anchor is early July).
    v_period_local := (date_trunc('month', v_anchor_local::TIMESTAMP) - INTERVAL '1 month')::DATE;
    v_period_start := make_timestamptz(
        EXTRACT(YEAR FROM v_period_local)::INT,
        EXTRACT(MONTH FROM v_period_local)::INT,
        EXTRACT(DAY FROM v_period_local)::INT,
        0, 0, 0,
        '+07'
    );
    v_anchor_day := make_timestamptz(
        EXTRACT(YEAR FROM v_anchor_local)::INT,
        EXTRACT(MONTH FROM v_anchor_local)::INT,
        EXTRACT(DAY FROM v_anchor_local)::INT,
        0, 0, 0,
        '+07'
    );

    -- 2026 Jan–May (10–20/day); months from v_period_local onward are covered by RMO below.
    FOR v_month_num IN 1..6 LOOP
        v_month_start := make_timestamptz(2026, v_month_num, 1, 0, 0, 0, '+07');
        IF v_month_start >= make_timestamptz(
            EXTRACT(YEAR FROM v_period_local)::INT,
            EXTRACT(MONTH FROM v_period_local)::INT,
            1, 0, 0, 0, '+07'
        ) THEN
            CONTINUE;
        END IF;

        v_day_local := make_date(2026, v_month_num, 1);
        LOOP
            EXIT WHEN v_day_local > LEAST(
                (make_date(2026, v_month_num, 1) + INTERVAL '1 month' - INTERVAL '1 day')::DATE,
                v_anchor_local
            );
            v_day_start := make_timestamptz(
                EXTRACT(YEAR FROM v_day_local)::INT,
                EXTRACT(MONTH FROM v_day_local)::INT,
                EXTRACT(DAY FROM v_day_local)::INT,
                0, 0, 0,
                '+07'
            );
            IF v_day_local = v_anchor_local THEN
                v_day_end := anchor_date;
            ELSE
                v_day_end := v_day_start + INTERVAL '1 day';
            END IF;
            IF v_day_end <= v_day_start THEN
                EXIT;
            END IF;

            v_cases_this_day := 10 + floor(random() * 11)::INT;
            FOR v_case_in_day IN 1..v_cases_this_day LOOP
                v_reported_at := grf_even_time_in_window(
                    v_day_start,
                    v_day_end,
                    v_case_in_day,
                    v_cases_this_day
                );
                IF v_reported_at >= anchor_date THEN
                    CONTINUE;
                END IF;
                v_seq := v_seq + 1;
                v_case_counter := v_case_counter + 1;
                v_case_id := gen_random_uuid();
                v_case_code := format('GRF-%s-%s', 2026, lpad(v_seq::TEXT, 6, '0'));
            v_category_idx := floor(random() * 4)::INT;
            v_weapon := random() < 0.22;
            v_happening := random() < 0.25;
            v_injured := random() < 0.20;
            SELECT s.score, s.level INTO v_score, v_level
            FROM grf_calc_urgency(v_category_idx, v_weapon, v_happening, v_injured) s;
            v_status := grf_pick_case_status(v_reported_at, anchor_date, random());
            v_ward_idx := 1 + floor(random() * 4)::INT;
            v_duty_officer := CASE v_ward_idx
                WHEN 1 THEN v_duty_officers[1 + (v_seq % 2)]
                WHEN 2 THEN v_duty_officers[3]
                WHEN 3 THEN v_duty_officers[4]
                ELSE v_duty_officers[5]
            END;

            INSERT INTO report_cases (
                id, case_code, category_id, description, occurred_at, reported_at, status,
                has_weapon, is_happening_now, has_injured_people,
                urgency_score, urgency_level, urgency_status, urgency_answers,
                province_code, ward_code, address_text, incident_location,
                handling_unit_id, receiving_unit_id,
                auto_assigned, version, created_at, updated_at
            ) VALUES (
                v_case_id,
                v_case_code,
                v_category_ids[v_category_idx + 1],
                format('Grafana seed case %s — TP.HCM %s', v_case_code, v_ward_codes[v_ward_idx]),
                v_reported_at - (random() * INTERVAL '4 hours'),
                v_reported_at,
                v_status,
                v_weapon,
                v_happening,
                v_injured,
                v_score,
                v_level,
                'Preliminary',
                jsonb_build_object(
                    'HAS_WEAPON', v_weapon,
                    'IS_HAPPENING_NOW', v_happening,
                    'HAS_INJURED_PEOPLE', v_injured
                ),
                '12',
                v_ward_codes[v_ward_idx],
                format('Địa chỉ demo, phường %s, TP.HCM', v_ward_codes[v_ward_idx]),
                grf_jitter_point(
                    v_ward_lons[v_ward_idx],
                    v_ward_lats[v_ward_idx],
                    0.027 + random() * 0.009
                ),
                v_unit_ids[v_ward_idx],
                v_unit_ids[v_ward_idx],
                FALSE,
                1,
                v_reported_at,
                v_reported_at
            );
            INSERT INTO case_assignments (case_id, user_id, assignment_role, added_by_user_id, created_at)
            VALUES (v_case_id, v_duty_officer, 'PRIMARY', v_duty_officer, v_reported_at);
            PERFORM grf_seed_case_lifecycle(
                v_case_id, v_status, v_reported_at, anchor_date, v_duty_officer
            );
            END LOOP;

            v_day_local := (v_day_local + INTERVAL '1 day')::DATE;
        END LOOP;
    END LOOP;

    -- Recent duty shifts (~300): evenly across the recent month period before anchor.
    FOR v_i IN 1..v_recent_shifts LOOP
        v_shift_counter := v_shift_counter + 1;
        v_shift_id := ('e0000002-0000-4000-8000-' || lpad(to_hex(v_shift_counter), 12, '0'))::UUID;
        v_ward_idx := 1 + ((v_i - 1) % 4);
        v_role := CASE WHEN v_i % 2 = 0 THEN 'DUTY_OFFICER' ELSE 'INVESTIGATOR' END;
        v_shift_hours := CASE (v_i % 3)
            WHEN 0 THEN 6
            WHEN 1 THEN 14
            ELSE 22
        END;
        v_shift_starts := grf_even_time_in_window(v_period_start, anchor_date, v_i, v_recent_shifts);
        v_shift_starts := date_trunc('day', v_shift_starts AT TIME ZONE 'Asia/Ho_Chi_Minh')
            AT TIME ZONE 'Asia/Ho_Chi_Minh'
            + make_interval(hours => v_shift_hours);
        v_shift_ends := v_shift_starts + INTERVAL '8 hours';
        IF v_shift_ends > anchor_date THEN
            v_shift_ends := anchor_date;
            v_shift_starts := v_shift_ends - INTERVAL '8 hours';
        END IF;
        IF v_shift_starts < v_period_start THEN
            v_shift_starts := v_period_start;
            v_shift_ends := v_shift_starts + INTERVAL '8 hours';
        END IF;
        IF v_shift_ends <= v_shift_starts THEN
            CONTINUE;
        END IF;

        IF v_role = 'DUTY_OFFICER' THEN
            v_officer := CASE v_ward_idx
                WHEN 1 THEN v_duty_officers[1 + ((v_i / 4) % 2)]
                WHEN 2 THEN v_duty_officers[3]
                WHEN 3 THEN v_duty_officers[4]
                ELSE v_duty_officers[5]
            END;
        ELSE
            v_officer := v_investigators[v_ward_idx];
        END IF;

        IF EXISTS (
            SELECT 1
            FROM duty_shifts existing
            WHERE existing.user_id = v_officer
              AND existing.starts_at < v_shift_ends
              AND existing.ends_at > v_shift_starts
        ) THEN
            CONTINUE;
        END IF;

        INSERT INTO duty_shifts (
            id, user_id, unit_id, role_on_duty, province_code, ward_code,
            starts_at, ends_at, created_at
        ) VALUES (
            v_shift_id,
            v_officer,
            v_unit_ids[v_ward_idx],
            v_role,
            '12',
            v_ward_codes[v_ward_idx],
            v_shift_starts,
            v_shift_ends,
            CURRENT_TIMESTAMP
        );
    END LOOP;

    -- Recent cases (RMO): 10–20/day from previous month day 1 through anchor.
    v_seq := 0;
    v_day_idx := 0;
    v_day_local := v_period_local;
    LOOP
        EXIT WHEN v_day_local > v_anchor_local;
        v_day_start := make_timestamptz(
            EXTRACT(YEAR FROM v_day_local)::INT,
            EXTRACT(MONTH FROM v_day_local)::INT,
            EXTRACT(DAY FROM v_day_local)::INT,
            0, 0, 0,
            '+07'
        );
        IF v_day_local = v_anchor_local THEN
            v_day_end := anchor_date;
        ELSE
            v_day_end := v_day_start + INTERVAL '1 day';
        END IF;
        IF v_day_end <= v_day_start THEN
            EXIT;
        END IF;

        v_cases_this_day := 10 + floor(random() * 11)::INT;

        FOR v_case_in_day IN 1..v_cases_this_day LOOP
            v_seq := v_seq + 1;
            v_case_counter := v_case_counter + 1;
            v_case_id := gen_random_uuid();
            v_case_code := format('GRF-2026-RMO-%s', lpad(v_seq::TEXT, 4, '0'));
            v_reported_at := grf_even_time_in_window(
                v_day_start,
                v_day_end,
                v_case_in_day,
                v_cases_this_day
            );

            v_category_idx := floor(random() * 4)::INT;
            v_weapon := random() < 0.28;
            v_happening := random() < 0.32;
            v_injured := random() < 0.22;
            IF (v_anchor_local - v_day_local) < 7 AND random() < 0.20 THEN
                v_weapon := TRUE;
                v_happening := TRUE;
            END IF;
            SELECT s.score, s.level INTO v_score, v_level
            FROM grf_calc_urgency(v_category_idx, v_weapon, v_happening, v_injured) s;
            v_status := grf_pick_case_status(v_reported_at, anchor_date, random());
            v_ward_idx := 1 + ((v_seq + v_day_idx) % 4);
            v_duty_officer := CASE v_ward_idx
                WHEN 1 THEN v_duty_officers[1 + (v_seq % 2)]
                WHEN 2 THEN v_duty_officers[3]
                WHEN 3 THEN v_duty_officers[4]
                ELSE v_duty_officers[5]
            END;

            INSERT INTO report_cases (
                id, case_code, category_id, description, occurred_at, reported_at, status,
                has_weapon, is_happening_now, has_injured_people,
                urgency_score, urgency_level, urgency_status, urgency_answers,
                province_code, ward_code, address_text, incident_location,
                handling_unit_id, receiving_unit_id,
                auto_assigned, version, created_at, updated_at
            ) VALUES (
                v_case_id,
                v_case_code,
                v_category_ids[v_category_idx + 1],
                format('Grafana seed month case %s — TP.HCM %s', v_case_code, v_ward_codes[v_ward_idx]),
                v_reported_at - make_interval(mins => (5 + floor(random() * 40))::INT),
                v_reported_at,
                v_status,
                v_weapon,
                v_happening,
                v_injured,
                v_score,
                v_level,
                'Preliminary',
                jsonb_build_object(
                    'HAS_WEAPON', v_weapon,
                    'IS_HAPPENING_NOW', v_happening,
                    'HAS_INJURED_PEOPLE', v_injured
                ),
                '12',
                v_ward_codes[v_ward_idx],
                format('Địa chỉ demo, phường %s, TP.HCM', v_ward_codes[v_ward_idx]),
                grf_jitter_point(
                    v_ward_lons[v_ward_idx],
                    v_ward_lats[v_ward_idx],
                    0.027 + random() * 0.009
                ),
                v_unit_ids[v_ward_idx],
                v_unit_ids[v_ward_idx],
                FALSE,
                1,
                v_reported_at,
                v_reported_at
            );
            INSERT INTO case_assignments (case_id, user_id, assignment_role, added_by_user_id, created_at)
            VALUES (v_case_id, v_duty_officer, 'PRIMARY', v_duty_officer, v_reported_at);
            PERFORM grf_seed_case_lifecycle(
                v_case_id, v_status, v_reported_at, anchor_date, v_duty_officer
            );
        END LOOP;

        v_day_local := (v_day_local + INTERVAL '1 day')::DATE;
        v_day_idx := v_day_idx + 1;
    END LOOP;

    metric := 'duty_shifts_inserted';
    value := (
        SELECT COUNT(*)
        FROM duty_shifts
        WHERE id >= v_shift_prefix
    );
    RETURN NEXT;

    metric := 'report_cases_inserted';
    value := v_case_counter;
    RETURN NEXT;

    -- case_status_histories_inserted metric removed: that table was dropped in V27 and
    -- grf_insert_status_transition now writes only case_events (1:1 with the old dual-write),
    -- so case_events_inserted below already covers it.
    metric := 'case_events_inserted';
    value := (
        SELECT COUNT(*)
        FROM case_events ce
        JOIN report_cases rc ON rc.id = ce.case_id
        WHERE rc.case_code LIKE 'GRF-%'
    );
    RETURN NEXT;

    metric := 'report_cases_last_24h';
    value := (
        SELECT COUNT(*)
        FROM report_cases
        WHERE case_code LIKE 'GRF-%'
          AND reported_at >= anchor_date - INTERVAL '24 hours'
          AND reported_at <= anchor_date
    );
    RETURN NEXT;

    metric := 'report_cases_last_7d';
    value := (
        SELECT COUNT(*)
        FROM report_cases
        WHERE case_code LIKE 'GRF-%'
          AND reported_at >= anchor_date - INTERVAL '7 days'
          AND reported_at <= anchor_date
    );
    RETURN NEXT;

    metric := 'report_cases_recent_month';
    value := (
        SELECT COUNT(*)
        FROM report_cases
        WHERE case_code LIKE 'GRF-%'
          AND reported_at >= v_period_start
          AND reported_at <= anchor_date
    );
    RETURN NEXT;

    metric := 'duty_shifts_recent_month';
    value := (
        SELECT COUNT(*)
        FROM duty_shifts
        WHERE id >= v_shift_prefix
          AND starts_at >= v_period_start
          AND starts_at <= anchor_date
    );
    RETURN NEXT;

    metric := 'new_backlog_over_24h';
    value := (
        SELECT COUNT(*)
        FROM report_cases
        WHERE case_code LIKE 'GRF-%'
          AND deleted_at IS NULL
          AND status = 'NEW'
          AND reported_at < anchor_date - INTERVAL '24 hours'
    );
    RETURN NEXT;

    metric := 'open_cases_total';
    value := (
        SELECT COUNT(*)
        FROM report_cases
        WHERE case_code LIKE 'GRF-%'
          AND deleted_at IS NULL
          AND status NOT IN ('RESOLVED', 'SPAM')
    );
    RETURN NEXT;

    -- case_status_histories.to_status is now case_events.payload->>'toStatus' (case_events is the
    -- sole source of truth post-V27; grf_insert_status_transition writes it with that same key).
    metric := 'resolved_via_investigation';
    value := (
        SELECT COUNT(DISTINCT rc.id)
        FROM report_cases rc
        JOIN case_events t ON t.case_id = rc.id AND t.payload->>'toStatus' = 'TRANSFERRED_TO_INVESTIGATION'
        JOIN case_events r ON r.case_id = rc.id AND r.payload->>'toStatus' = 'RESOLVED'
        WHERE rc.case_code LIKE 'GRF-%'
          AND rc.deleted_at IS NULL
          AND rc.status = 'RESOLVED'
    );
    RETURN NEXT;

    metric := 'resolved_at_ward';
    value := (
        SELECT COUNT(DISTINCT rc.id)
        FROM report_cases rc
        JOIN case_events v ON v.case_id = rc.id AND v.payload->>'toStatus' = 'VERIFYING'
        JOIN case_events r ON r.case_id = rc.id AND r.payload->>'toStatus' = 'RESOLVED'
        WHERE rc.case_code LIKE 'GRF-%'
          AND rc.deleted_at IS NULL
          AND rc.status = 'RESOLVED'
          AND NOT EXISTS (
              SELECT 1 FROM case_events t
              WHERE t.case_id = rc.id AND t.payload->>'toStatus' = 'TRANSFERRED_TO_INVESTIGATION'
          )
    );
    RETURN NEXT;
END;
$$;
