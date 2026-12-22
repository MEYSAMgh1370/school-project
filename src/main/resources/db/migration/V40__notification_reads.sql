create table bale.notification_reads (
    school_id bigint not null,
    user_id bigint not null,
    item_key text not null,
    read_at timestamptz not null default now(),
    primary key (school_id, user_id, item_key)
);
