-- The colour theme the person chose on the Settings page: DARK (the default) or LIGHT.
alter table account_preferences add column theme varchar(5) not null default 'DARK';
