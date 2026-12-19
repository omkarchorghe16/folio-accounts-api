-- More Settings choices: how dates and numbers read, denser tables and the AI provider new analyses start with.
alter table account_preferences add column date_format varchar(5) not null default 'DMY';
alter table account_preferences add column number_format varchar(14) not null default 'AUTO';
alter table account_preferences add column compact_tables boolean not null default false;
alter table account_preferences add column ai_provider varchar(10) not null default 'GEMINI';

-- A person can delete their own account. Nothing is erased: the row keeps its data and its status becomes DELETED, which
-- stops every sign in and token (the code already accepts only ACTIVE). The email stays taken.
alter table accounts add column deleted_at timestamp with time zone;
