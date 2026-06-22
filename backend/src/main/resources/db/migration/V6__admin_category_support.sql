CREATE TABLE category_change_audit (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES crime_categories(id),
    category_code TEXT NOT NULL,
    actor_user_id UUID NOT NULL REFERENCES users(id),
    operation TEXT NOT NULL,
    before_state JSONB,
    after_state JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_category_change_audit_category_id ON category_change_audit(category_id);
CREATE INDEX idx_category_change_audit_actor ON category_change_audit(actor_user_id);

INSERT INTO permissions (id, code, description, created_at) VALUES
    ('d0000001-0000-4000-8000-00000000000c', 'crime_category:manage', 'Admin CRUD crime categories', CURRENT_TIMESTAMP);

INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000006', 'd0000001-0000-4000-8000-00000000000c');

