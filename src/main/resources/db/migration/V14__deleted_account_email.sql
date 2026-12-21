-- A deleted account keeps its data, but its email is free again: the address moves here and the email column gets a
-- placeholder that nobody can sign in with, so the same address can register a new account (useful for testing).
alter table accounts add column email_before_deletion varchar(254);
update accounts set email_before_deletion = email, email = 'deleted-' || id || '@deleted.invalid' where status = 'DELETED';
