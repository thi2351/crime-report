-- H2 / integration-test dynamic urgency scoring (extends V22 test script).

ALTER TABLE urgency_scoring_criteria ADD COLUMN IF NOT EXISTS label VARCHAR(255) NOT NULL DEFAULT '';
ALTER TABLE urgency_scoring_criteria ADD COLUMN IF NOT EXISTS question_text VARCHAR(500) NOT NULL DEFAULT '';
ALTER TABLE urgency_scoring_criteria ADD COLUMN IF NOT EXISTS sort_order INT NOT NULL DEFAULT 0;
ALTER TABLE urgency_scoring_criteria ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE;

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

CREATE TABLE IF NOT EXISTS crime_category_urgency_criteria (
    category_id UUID NOT NULL,
    criterion_code VARCHAR(50) NOT NULL,
    PRIMARY KEY (category_id, criterion_code)
);

MERGE INTO crime_category_urgency_criteria (category_id, criterion_code) KEY (category_id, criterion_code)
SELECT c.id, u.criterion_code
FROM crime_categories c, urgency_scoring_criteria u;

ALTER TABLE report_cases ADD COLUMN IF NOT EXISTS urgency_answers VARCHAR(10000);
