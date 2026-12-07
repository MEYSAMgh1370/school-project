alter table academic.homework_submissions
    add column revision bigint not null default 1 check (revision > 0);
