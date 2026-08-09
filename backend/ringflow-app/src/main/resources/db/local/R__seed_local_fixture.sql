INSERT INTO ringflow.identity_user (
    id, tenant_id, feishu_user_id, display_name, state, platform_admin,
    permission_version, created_at, updated_at
) VALUES (
    '22222222-2222-4222-8222-222222222222',
    '11111111-1111-4111-8111-111111111111',
    'local-rd-leader', '本地研发负责人', 'ACTIVE', false, 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.identity_user (
    id, tenant_id, feishu_user_id, display_name, state, platform_admin,
    permission_version, created_at, updated_at
) VALUES (
    '99999999-9999-4999-8999-999999999999',
    '11111111-1111-4111-8111-111111111111',
    'local-pm', '本地项目经理', 'ACTIVE', false, 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.business_calendar (
    id, tenant_id, name, zone_id, calendar_version, row_version, created_at, updated_at
) VALUES (
    '44444444-4444-4444-8444-444444444444',
    '11111111-1111-4111-8111-111111111111',
    '中国标准工作日', 'Asia/Shanghai', 1, 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.project (
    id, tenant_id, name, code, timezone, state, row_version, created_at, updated_at
) VALUES (
    '33333333-3333-4333-8333-333333333333',
    '11111111-1111-4111-8111-111111111111',
    'RingFlow 联调项目', 'RF-INT', 'Asia/Shanghai', 'ACTIVE', 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.build (
    id, tenant_id, project_id, calendar_id, code, name, target_date,
    state, row_version, created_at, updated_at
) VALUES (
    '55555555-5555-4555-8555-555555555555',
    '11111111-1111-4111-8111-111111111111',
    '33333333-3333-4333-8333-333333333333',
    '44444444-4444-4444-8444-444444444444',
    'EVT', 'EVT Build', current_date + 60, 'ACTIVE', 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.project_membership (
    id, tenant_id, project_id, project_name, user_id, role, grade,
    professional_scope, state, row_version, created_at, updated_at
) VALUES (
    '88888888-8888-4888-8888-888888888888',
    '11111111-1111-4111-8111-111111111111',
    '33333333-3333-4333-8333-333333333333',
    'RingFlow 联调项目', '22222222-2222-4222-8222-222222222222',
    'RD', 'LEADER', 'RD', 'ACTIVE', 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.project_membership (
    id, tenant_id, project_id, project_name, user_id, role, grade,
    professional_scope, state, row_version, created_at, updated_at
) VALUES (
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
    '11111111-1111-4111-8111-111111111111',
    '33333333-3333-4333-8333-333333333333',
    'RingFlow 联调项目', '99999999-9999-4999-8999-999999999999',
    'PM', 'STAFF', NULL, 'ACTIVE', 1, now(), now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.bom_version (
    id, tenant_id, project_id, build_id, version_number, state,
    row_version, created_by, created_at
) VALUES (
    '66666666-6666-4666-8666-666666666666',
    '11111111-1111-4111-8111-111111111111',
    '33333333-3333-4333-8333-333333333333',
    '55555555-5555-4555-8555-555555555555',
    1, 'DRAFT', 1, '22222222-2222-4222-8222-222222222222', now()
) ON CONFLICT (id) DO NOTHING;

INSERT INTO ringflow.bom_occurrence (
    id, tenant_id, project_id, build_id, bom_version_id, parent_id,
    occurrence_path, depth, part_ref, display_name, quantity, unit,
    readiness, lifecycle, row_version, created_by, created_at, updated_at
) VALUES (
    '77777777-7777-4777-8777-777777777777',
    '11111111-1111-4111-8111-111111111111',
    '33333333-3333-4333-8333-333333333333',
    '55555555-5555-4555-8555-555555555555',
    '66666666-6666-4666-8666-666666666666', NULL,
    '77777777-7777-4777-8777-777777777777', 0,
    'RF-ROOT', '整机', 1, 'EA', 'INCOMPLETE', 'ACTIVE', 1,
    '22222222-2222-4222-8222-222222222222', now(), now()
) ON CONFLICT (id) DO NOTHING;
