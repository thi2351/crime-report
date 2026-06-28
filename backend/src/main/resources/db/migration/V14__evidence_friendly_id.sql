ALTER TABLE evidence_files ADD COLUMN friendly_evidence_id TEXT;

UPDATE evidence_files
SET friendly_evidence_id = 'EVD-LEGACY-' || upper(replace(id::text, '-', ''))
WHERE friendly_evidence_id IS NULL;

ALTER TABLE evidence_files ALTER COLUMN friendly_evidence_id SET NOT NULL;

CREATE UNIQUE INDEX idx_evidence_files_friendly_evidence_id ON evidence_files(friendly_evidence_id);
