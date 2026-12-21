-- Getting back into an account without email: a recovery code shown once (at registration, after a reset, or when the
-- person asks for a new one). Only its SHA-256 hash is stored, so a copy of this table cannot reset anyone's password.
alter table accounts add column recovery_code_hash varchar(64);
alter table accounts add column recovery_code_created_at timestamp with time zone;

-- An admin can give a person a temporary password; the person must choose their own at the next sign in.
alter table accounts add column must_change_password boolean not null default false;

-- Date of birth and investment focus are optional at registration now (they can be added on the profile).
alter table accounts alter column date_of_birth drop not null;

-- The admin can close registration. Empty (or any value but 'false') means open.
insert into site_settings (setting_key) values ('registrationOpen');
