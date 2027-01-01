-- Comparing a third and a fourth item on the Compare page: a part of a page, not a page. Admins only for now; an admin opens
-- it for users under Page access. No phone app has it, so it is off there.
insert into feature_flags (feature_key, label, sort_order) values ('compare-more', 'Compare 3 or 4', 83);
insert into role_feature_access (role, feature_key, is_enabled) values ('USER', 'compare-more', false), ('ADMIN', 'compare-more', true);
insert into mobile_feature_access (platform, feature_key, is_enabled) values ('IOS', 'compare-more', false), ('ANDROID', 'compare-more', false);
