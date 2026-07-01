-- Category base urgency score + global scoring criteria and level thresholds.

ALTER TABLE crime_categories
    ADD COLUMN base_urgency_score INT NOT NULL DEFAULT 0;

UPDATE crime_categories
SET base_urgency_score = CASE default_urgency_level
    WHEN 'LOW' THEN 0
    WHEN 'MEDIUM' THEN 15
    WHEN 'HIGH' THEN 35
    WHEN 'CRITICAL' THEN 50
    ELSE 0
    END;

CREATE TABLE urgency_scoring_criteria (
    criterion_code VARCHAR(50) PRIMARY KEY,
    weight           INT NOT NULL,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE urgency_level_thresholds (
    urgency_level VARCHAR(50) PRIMARY KEY,
    min_score     INT NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO urgency_scoring_criteria (criterion_code, weight, updated_at) VALUES
    ('HAS_WEAPON', 40, CURRENT_TIMESTAMP),
    ('IS_HAPPENING_NOW', 30, CURRENT_TIMESTAMP),
    ('HAS_INJURED_PEOPLE', 30, CURRENT_TIMESTAMP);

INSERT INTO urgency_level_thresholds (urgency_level, min_score, updated_at) VALUES
    ('CRITICAL', 80, CURRENT_TIMESTAMP),
    ('HIGH', 50, CURRENT_TIMESTAMP),
    ('MEDIUM', 25, CURRENT_TIMESTAMP),
    ('LOW', 0, CURRENT_TIMESTAMP);
