-- Crypto is open to every signed-in person, like Sectors and ETFs. An earlier switch-off for the USER role is undone;
-- the admin can still turn it off again on the Admin > Page access matrix.
insert into role_feature_access (role, feature_key, is_enabled)
    select 'USER', 'crypto', true
    where not exists (select 1 from role_feature_access where role = 'USER' and feature_key = 'crypto');
update role_feature_access set is_enabled = true, updated_at = current_timestamp
    where role = 'USER' and feature_key = 'crypto';
