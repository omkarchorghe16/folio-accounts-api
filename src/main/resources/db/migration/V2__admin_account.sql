-- The admin is an account like any other, marked by its role and signing in with a username. The row itself is created at
-- start-up by AdminAccountSeeder (its password must be hashed by the application).
alter table accounts add column username varchar(80);
alter table accounts add column role varchar(10) not null default 'USER';
create unique index uq_accounts_username on accounts (username);
alter table accounts add constraint ck_accounts_role check (role in ('USER', 'ADMIN'));
