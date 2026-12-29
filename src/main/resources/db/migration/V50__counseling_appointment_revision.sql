alter table academic.counseling_appointments
    add column revision bigint not null default 1 check (revision >= 1);
