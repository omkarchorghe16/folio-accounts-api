-- Which markets a page has, and whether each role may use each market on that page. A page that has no market (Crypto, the
-- two watchlist pages, which are already one market each) keeps both columns false. Missing access row means on.
alter table feature_flags add column has_us boolean not null default false;
alter table feature_flags add column has_india boolean not null default false;

update feature_flags set has_us = true, has_india = true
    where feature_key in ('dashboard', 'portfolio', 'sectors', 'stocks', 'ipo', 'etfs');
update feature_flags set has_india = true where feature_key = 'mutual-funds';

-- One flag for the US and one for India, for each role and page.
alter table role_feature_access add column us_enabled boolean not null default true;
alter table role_feature_access add column india_enabled boolean not null default true;
