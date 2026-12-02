-- Intended only for a fresh local/test database.
INSERT INTO organizations (slug, display_name, state)
VALUES ('test-orbit', 'مؤسسة اختبار المدار', 'active'),
       ('test-garden', 'مؤسسة اختبار الحديقة', 'active')
ON CONFLICT (slug) DO NOTHING;

INSERT INTO organization_roles (organization_id, role_key)
SELECT o.id, role_key FROM organizations o
CROSS JOIN (VALUES ('owner'), ('operations'), ('finance'), ('technician')) AS roles (role_key)
WHERE o.slug IN ('test-orbit', 'test-garden')
ON CONFLICT DO NOTHING;

INSERT INTO service_types (code, label_ar) VALUES ('test-maintenance', 'صيانة تجريبية')
ON CONFLICT (code) DO NOTHING;

INSERT INTO organization_services (organization_id, service_type_id, amount_minor, currency, duration_minutes)
SELECT o.id, s.id, 5000, 'SAR', 60 FROM organizations o CROSS JOIN service_types s
WHERE o.slug IN ('test-orbit', 'test-garden') AND s.code = 'test-maintenance'
ON CONFLICT (organization_id, service_type_id) DO NOTHING;
