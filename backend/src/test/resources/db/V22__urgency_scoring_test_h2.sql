-- H2 / integration-test urgency scoring tables (crime_categories.base_urgency_score from JPA).

CREATE TABLE IF NOT EXISTS urgency_scoring_criteria (
    criterion_code VARCHAR(50) PRIMARY KEY,
    weight           INT NOT NULL,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS urgency_level_thresholds (
    urgency_level VARCHAR(50) PRIMARY KEY,
    min_score     INT NOT NULL,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

MERGE INTO urgency_scoring_criteria (criterion_code, weight, updated_at) KEY (criterion_code) VALUES
    ('HAS_WEAPON', 40, CURRENT_TIMESTAMP),
    ('IS_HAPPENING_NOW', 30, CURRENT_TIMESTAMP),
    ('HAS_INJURED_PEOPLE', 30, CURRENT_TIMESTAMP);

MERGE INTO urgency_level_thresholds (urgency_level, min_score, updated_at) KEY (urgency_level) VALUES
    ('CRITICAL', 80, CURRENT_TIMESTAMP),
    ('HIGH', 50, CURRENT_TIMESTAMP),
    ('MEDIUM', 25, CURRENT_TIMESTAMP),
    ('LOW', 0, CURRENT_TIMESTAMP);

UPDATE crime_categories
SET base_urgency_score = CASE default_urgency_level
    WHEN 'LOW' THEN 0
    WHEN 'MEDIUM' THEN 15
    WHEN 'HIGH' THEN 35
    WHEN 'CRITICAL' THEN 50
    ELSE 0
    END;
