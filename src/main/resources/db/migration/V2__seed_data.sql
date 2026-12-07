INSERT INTO app_users (user_id, display_name, role) VALUES
    ('rm.anna', 'Anna Lindqvist', 'RM'),
    ('reviewer.erik', 'Erik Holm', 'REVIEWER'),
    ('viewer.sara', 'Sara Berg', 'INTERNAL');

INSERT INTO mortgage_applications (application_id, applicant_name, loan_amount, base_rate_bps, created_at) VALUES
    ('APP-1001', 'Astrid Lindholm', 3500000, 425, TIMESTAMP WITH TIME ZONE '2026-12-01T09:00:00Z'),
    ('APP-1002', 'Henrik Nystrom', 5200000, 410, TIMESTAMP WITH TIME ZONE '2026-12-01T10:15:00Z'),
    ('APP-1003', 'Maja Soderberg', 2800000, 440, TIMESTAMP WITH TIME ZONE '2026-12-01T11:30:00Z');

INSERT INTO pricing_exception_requests (
    id, application_id, requested_discount_bps, reason, status, version, lock_version,
    created_by, created_at, updated_at, decided_by, decided_at, decision_comment
) VALUES
    (
        '11111111-1111-1111-1111-111111111101',
        'APP-1001',
        35,
        'Competitive retention offer for long-standing deposit customer',
        'PENDING',
        1,
        0,
        'rm.anna',
        TIMESTAMP WITH TIME ZONE '2026-12-02T08:30:00Z',
        TIMESTAMP WITH TIME ZONE '2026-12-02T08:30:00Z',
        NULL,
        NULL,
        NULL
    ),
    (
        '11111111-1111-1111-1111-111111111102',
        'APP-1002',
        50,
        'Private banking relationship discount matched against competitor quote',
        'APPROVED',
        2,
        2,
        'rm.anna',
        TIMESTAMP WITH TIME ZONE '2026-12-02T09:00:00Z',
        TIMESTAMP WITH TIME ZONE '2026-12-02T11:00:00Z',
        'reviewer.erik',
        TIMESTAMP WITH TIME ZONE '2026-12-02T11:00:00Z',
        'Approved after verifying collateral LTV under 65%'
    ),
    (
        '11111111-1111-1111-1111-111111111103',
        'APP-1003',
        180,
        'Customer requested 180 bps discount to match promotional rate',
        'DECLINED',
        1,
        1,
        'rm.anna',
        TIMESTAMP WITH TIME ZONE '2026-12-03T10:00:00Z',
        TIMESTAMP WITH TIME ZONE '2026-12-03T14:20:00Z',
        'reviewer.erik',
        TIMESTAMP WITH TIME ZONE '2026-12-03T14:20:00Z',
        'Discount exceeds margin floor for this LTV band'
    );

INSERT INTO pricing_exception_history (
    request_id, event_type, actor_id, actor_role, occurred_at, version, discount_bps, notes
) VALUES
    (
        '11111111-1111-1111-1111-111111111101',
        'CREATED',
        'rm.anna',
        'RM',
        TIMESTAMP WITH TIME ZONE '2026-12-02T08:30:00Z',
        1,
        35,
        'Competitive retention offer for long-standing deposit customer'
    ),
    (
        '11111111-1111-1111-1111-111111111102',
        'CREATED',
        'rm.anna',
        'RM',
        TIMESTAMP WITH TIME ZONE '2026-12-02T09:00:00Z',
        1,
        40,
        'Initial private banking relationship discount request'
    ),
    (
        '11111111-1111-1111-1111-111111111102',
        'REVISED',
        'rm.anna',
        'RM',
        TIMESTAMP WITH TIME ZONE '2026-12-02T10:00:00Z',
        2,
        50,
        'Private banking relationship discount matched against competitor quote'
    ),
    (
        '11111111-1111-1111-1111-111111111102',
        'APPROVED',
        'reviewer.erik',
        'REVIEWER',
        TIMESTAMP WITH TIME ZONE '2026-12-02T11:00:00Z',
        2,
        50,
        'Approved after verifying collateral LTV under 65%'
    ),
    (
        '11111111-1111-1111-1111-111111111103',
        'CREATED',
        'rm.anna',
        'RM',
        TIMESTAMP WITH TIME ZONE '2026-12-03T10:00:00Z',
        1,
        180,
        'Customer requested 180 bps discount to match promotional rate'
    ),
    (
        '11111111-1111-1111-1111-111111111103',
        'DECLINED',
        'reviewer.erik',
        'REVIEWER',
        TIMESTAMP WITH TIME ZONE '2026-12-03T14:20:00Z',
        1,
        180,
        'Discount exceeds margin floor for this LTV band'
    );
