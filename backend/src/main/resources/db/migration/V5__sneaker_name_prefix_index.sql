-- Kratki upiti (1-2 znaka) u katalogu traze po pocetku naziva; trigram indeks tada ne pomaze
CREATE INDEX ix_sneakers_name_prefix ON sneakers (lower(name) text_pattern_ops);
