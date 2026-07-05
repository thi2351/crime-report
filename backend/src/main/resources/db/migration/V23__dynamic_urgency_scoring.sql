-- Dynamic urgency scoring: criteria metadata, category mapping, JSON answers.

ALTER TABLE urgency_scoring_criteria
    ADD COLUMN label VARCHAR(255) NOT NULL DEFAULT '',
    ADD COLUMN question_text VARCHAR(500) NOT NULL DEFAULT '',
    ADD COLUMN sort_order INT NOT NULL DEFAULT 0,
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE urgency_scoring_criteria SET
    label = CASE criterion_code
        WHEN 'HAS_WEAPON' THEN 'Có vũ khí'
        WHEN 'IS_HAPPENING_NOW' THEN 'Đang diễn ra'
        WHEN 'HAS_INJURED_PEOPLE' THEN 'Có người bị thương'
        ELSE criterion_code
    END,
    question_text = CASE criterion_code
        WHEN 'HAS_WEAPON' THEN 'Vụ việc có liên quan đến vũ khí không?'
        WHEN 'IS_HAPPENING_NOW' THEN 'Vụ việc đang diễn ra ngay bây giờ không?'
        WHEN 'HAS_INJURED_PEOPLE' THEN 'Có người bị thương không?'
        ELSE criterion_code
    END,
    sort_order = CASE criterion_code
        WHEN 'HAS_WEAPON' THEN 1
        WHEN 'IS_HAPPENING_NOW' THEN 2
        WHEN 'HAS_INJURED_PEOPLE' THEN 3
        ELSE 99
    END,
    is_active = TRUE;

CREATE TABLE crime_category_urgency_criteria (
    category_id UUID NOT NULL REFERENCES crime_categories (id) ON DELETE CASCADE,
    criterion_code VARCHAR(50) NOT NULL REFERENCES urgency_scoring_criteria (criterion_code) ON DELETE CASCADE,
    PRIMARY KEY (category_id, criterion_code)
);

CREATE INDEX idx_crime_category_urgency_criteria_code
    ON crime_category_urgency_criteria (criterion_code);

INSERT INTO crime_category_urgency_criteria (category_id, criterion_code)
SELECT c.id, u.criterion_code
FROM crime_categories c
CROSS JOIN urgency_scoring_criteria u;

ALTER TABLE report_cases
    ADD COLUMN urgency_answers JSONB;
