-- Page access in the phone apps, apart from the web app's: one row per app and page, for users only. Admins see every page on
-- a phone, so there is no role here. A page with no row counts as on; a migration that adds a page adds its two rows.
create table mobile_feature_access (
    platform varchar(10) not null,
    feature_key varchar(40) not null references feature_flags (feature_key),
    is_enabled boolean not null default true,
    us_enabled boolean not null default true,
    india_enabled boolean not null default true,
    updated_at timestamp with time zone not null default current_timestamp,
    primary key (platform, feature_key),
    constraint ck_mobile_feature_access_platform check (platform in ('IOS', 'ANDROID'))
);

-- iOS starts as the web app is for users today, so nothing changes on the phone.
insert into mobile_feature_access (platform, feature_key, is_enabled, us_enabled, india_enabled)
    select 'IOS', page.feature_key, coalesce(web.is_enabled, true), coalesce(web.us_enabled, true), coalesce(web.india_enabled, true)
    from feature_flags page
    left join role_feature_access web on web.feature_key = page.feature_key and web.role = 'USER';

-- There is no Android app yet: every page starts off. The markets stay on, so one switch opens a page later.
insert into mobile_feature_access (platform, feature_key, is_enabled)
    select 'ANDROID', feature_key, false from feature_flags;
