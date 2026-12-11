-- Admin nalozi se ne registruju preko aplikacije. Ovo je poznat nalog za demonstraciju (lozinka: Admin12345).
INSERT INTO users (email, password_hash, first_name, last_name, role, active, card_number, card_holder, card_expiry)
VALUES ('admin@onlykicks.com', '$2b$10$UUqXDe6tW6UG/vX5TP5ZR.e3r5gD8PbAQuXqBHMZIq8biYhNJoWx.', 'Admin', 'OnlyKicks',
        'ADMIN', TRUE, '4000000000000002', 'ADMIN ONLYKICKS', '12/30')
ON CONFLICT DO NOTHING;
