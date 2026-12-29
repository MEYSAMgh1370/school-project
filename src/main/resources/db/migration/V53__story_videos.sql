alter table school.posts add column has_video boolean not null default false
    check (not has_video or kind = 'STORY');

create table school.story_videos (
    post_id bigint primary key references school.posts(id) on delete cascade,
    content bytea not null check (octet_length(content) between 1 and 6291456)
);
