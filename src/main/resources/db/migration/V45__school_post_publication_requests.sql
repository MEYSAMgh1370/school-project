create table school.post_publication_requests (
    school_id bigint not null references school.schools (id) on delete cascade,
    author_user_id bigint not null references iam.users (id) on delete cascade,
    request_id varchar(32) not null,
    post_id bigint references school.posts (id) on delete set null,
    primary key (school_id, author_user_id, request_id)
);

create index school_post_publication_requests_post_idx on school.post_publication_requests (post_id);
