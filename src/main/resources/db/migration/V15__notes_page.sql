-- The Notes page, between Mutual Funds and the watchlists in the menu. Open to both roles; it has no US or India part.
insert into feature_flags (feature_key, label, sort_order) values ('notes', 'Notes', 85);
insert into role_feature_access (role, feature_key, is_enabled) values ('USER', 'notes', true), ('ADMIN', 'notes', true);
