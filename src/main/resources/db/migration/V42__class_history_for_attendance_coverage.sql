alter table academic.classes
    add column first_known_at timestamptz not null default current_timestamp,
    add column creation_tracked boolean not null default false;

-- Rows present at migration have an observation date. New rows have a creation date.
alter table academic.classes alter column creation_tracked set default true;
