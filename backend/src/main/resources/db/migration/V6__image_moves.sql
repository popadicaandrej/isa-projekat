-- Premestanje slike iz tmp/ u trajnu putanju koje jos nije uspelo (npr. MinIO je bio nedostupan).
-- Upisuje se u istoj transakciji kao korisnik ili patika, a zakazani posao ga ponavlja dok ne uspe.
CREATE TABLE image_moves (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tmp_key         VARCHAR(255) NOT NULL,
    final_key       VARCHAR(255) NOT NULL,
    -- Ako je slika avatar: korisniku se kljuc upisuje tek kad je fajl zaista na mestu
    user_id         BIGINT REFERENCES users (id) ON DELETE CASCADE,
    attempts        INT          NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ  NOT NULL,
    last_error      TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_image_moves_next_attempt ON image_moves (next_attempt_at);
CREATE INDEX ix_image_moves_user ON image_moves (user_id);
