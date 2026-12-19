-- Page access per role instead of one switch for everybody: a row says whether people of a role may open a page of the
-- web app. A page with no row for a role counts as on. What was switched off before stays off for users; admins keep all.
create table role_feature_access (
    role varchar(10) not null,
    feature_key varchar(40) not null references feature_flags (feature_key),
    is_enabled boolean not null default true,
    updated_at timestamp with time zone not null default current_timestamp,
    primary key (role, feature_key)
);

insert into role_feature_access (role, feature_key, is_enabled)
    select 'USER', feature_key, is_enabled from feature_flags;
insert into role_feature_access (role, feature_key, is_enabled)
    select 'ADMIN', feature_key, true from feature_flags;

alter table feature_flags drop column is_enabled;
