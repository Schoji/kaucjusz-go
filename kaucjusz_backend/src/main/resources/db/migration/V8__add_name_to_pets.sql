ALTER TABLE pets
    ADD COLUMN name varchar(50) NOT NULL DEFAULT 'Kaucjusz',
    ADD CONSTRAINT chk_pets_name_not_blank CHECK (length(btrim(name)) > 0);