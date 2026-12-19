-- What a person chose on the Settings page, kept with the account so it follows them to every device. One row per account,
-- written the first time they save; no row means the defaults (start page: the app's own, market US, amounts shown).
create table account_preferences (
    account_id bigint primary key references accounts (id) on delete cascade,
    start_page varchar(40) references feature_flags (feature_key),
    default_market varchar(5) not null default 'US',
    hide_amounts boolean not null default false,
    updated_at timestamp with time zone not null default current_timestamp
);
