-- Website switches for every app, set on the web app's Admin > Page and website access.
-- 1. US ETFs get switches of their own: link-us-... is now for US stocks only.
-- 2. The Google searches on the IPO page get a switch for each market.
-- 3. A phone app has website switches for admins too. Pages keep none there: an admin sees every page on a phone.
-- All are on, except what was switched off before: that choice is copied to the new switches.
alter table mobile_feature_access add column admin_enabled boolean not null default true;

update feature_flags set label = replace(label, 'US stocks and ETFs', 'US stocks') where feature_key like 'link-us-%';

insert into feature_flags (feature_key, label, sort_order) values
    ('link-us-etf-yahoo-finance', 'Link, US ETFs: Yahoo Finance', 215),
    ('link-us-etf-tradingview', 'Link, US ETFs: TradingView', 216),
    ('link-us-etf-finviz', 'Link, US ETFs: Finviz', 217),
    ('link-us-etf-google-finance', 'Link, US ETFs: Google Finance', 218),
    ('link-us-etf-google-images', 'Link, US ETFs: Google image search', 219),
    ('link-ipo-us-google', 'Link, IPO: Google search for a US IPO', 240),
    ('link-ipo-india-google', 'Link, IPO: Google search for an India IPO', 241);

insert into role_feature_access (role, feature_key, is_enabled)
    select role, replace(feature_key, 'link-us-', 'link-us-etf-'), is_enabled
    from role_feature_access
    where feature_key like 'link-us-%';

-- The iOS app followed the web app's website switches until now: it starts with the same choices.
insert into mobile_feature_access (platform, feature_key, is_enabled, admin_enabled)
    select 'IOS', page.feature_key, coalesce(users.is_enabled, true), coalesce(admins.is_enabled, true)
    from feature_flags page
    left join role_feature_access users on users.feature_key = page.feature_key and users.role = 'USER'
    left join role_feature_access admins on admins.feature_key = page.feature_key and admins.role = 'ADMIN'
    where page.feature_key like 'link-%';

-- Android: V21 switched its websites off before anyone could choose; they start on like the others.
update mobile_feature_access set is_enabled = true where platform = 'ANDROID' and feature_key like 'link-%';
insert into mobile_feature_access (platform, feature_key)
    select 'ANDROID', feature_key from feature_flags where feature_key like 'link-us-etf-%' or feature_key like 'link-ipo-%';
