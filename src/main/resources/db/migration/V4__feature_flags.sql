-- A switch for each part of the web app that the admin can turn on or off for every user. Missing key means on.
create table feature_flags (
    feature_key varchar(40) primary key,
    label varchar(80) not null,
    is_enabled boolean not null default true,
    sort_order integer not null,
    updated_at timestamp with time zone not null default current_timestamp
);

insert into feature_flags (feature_key, label, sort_order) values
    ('dashboard', 'Dashboard', 10),
    ('portfolio', 'Portfolio', 20),
    ('sectors', 'Sectors', 30),
    ('stocks', 'Stock screener', 40),
    ('ipo', 'IPO', 50),
    ('etfs', 'ETFs', 60),
    ('crypto', 'Crypto', 70),
    ('mutual-funds', 'Mutual Funds', 80),
    ('watchlist-us', 'US Watchlist', 90),
    ('watchlist-india', 'India Watchlist', 100);
