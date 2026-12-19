-- Website details the admin edits: company contact (shown on the About page) and the Android and iOS store links
-- (turned into QR codes in the browser). One row per setting; a missing or empty value is simply not shown.
create table site_settings (
    setting_key varchar(40) primary key,
    setting_value varchar(500) not null default '',
    updated_at timestamp with time zone not null default current_timestamp
);

insert into site_settings (setting_key) values
    ('legalName'), ('registration'), ('phone'), ('email'), ('address'), ('website'), ('androidUrl'), ('iosUrl');
