create table school.public_portals (
    school_id              bigint primary key references school.schools (id) on delete cascade,
    revision               bigint not null check (revision > 0),
    draft_introduction     varchar(2000) not null,
    draft_address          varchar(300),
    draft_phone            varchar(40),
    draft_office_hours     varchar(160),
    published_introduction varchar(2000),
    published_address      varchar(300),
    published_phone        varchar(40),
    published_office_hours varchar(160),
    published_at           timestamptz,
    constraint public_portal_snapshot_complete check (
        (published_introduction is not null and published_at is not null)
        or (published_introduction is null and published_at is null
            and published_address is null and published_phone is null and published_office_hours is null)
    )
);
