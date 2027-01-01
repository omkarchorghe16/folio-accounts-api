-- When an admin last ran each check of Admin > Other actions, and whether it passed. One row per check, written over each time.
create table admin_check_runs (
    check_name varchar(40) primary key,
    last_run_at timestamp with time zone not null,
    last_run_ok boolean not null
);
