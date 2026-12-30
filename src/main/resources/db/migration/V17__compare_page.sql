-- The Compare page, after Mutual Funds in the menu. Open to both roles; the tabs follow the switches of each kind's own page.
insert into feature_flags (feature_key, label, sort_order) values ('compare', 'Compare', 82);
insert into role_feature_access (role, feature_key, is_enabled) values ('USER', 'compare', true), ('ADMIN', 'compare', true);
