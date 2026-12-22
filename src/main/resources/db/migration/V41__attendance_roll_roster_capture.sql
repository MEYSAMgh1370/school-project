alter table attendance.rolls
    add column roster_captured boolean not null default false;

-- Existing snapshot rows prove that a roster was recorded. Rolls with no rows
-- may predate snapshots, so keep the legacy fallback for those rolls.
update attendance.rolls as roll
set roster_captured = true
where exists (
    select 1 from attendance.roll_students as student
    where student.class_id = roll.class_id
      and student.day = roll.day
      and student.school_id = roll.school_id
);
