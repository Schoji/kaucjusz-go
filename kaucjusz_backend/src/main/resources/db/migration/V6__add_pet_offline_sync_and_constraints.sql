ALTER TABLE pets
    ADD COLUMN rng_seed VARCHAR(64),
    ADD COLUMN action_seq BIGINT NOT NULL DEFAULT 0;

UPDATE pets
SET rng_seed = md5(random()::text || clock_timestamp()::text || id::text)
            || md5(random()::text || clock_timestamp()::text || user_id::text)
WHERE rng_seed IS NULL;

ALTER TABLE pets
    ALTER COLUMN rng_seed SET NOT NULL;

UPDATE pets
SET last_interaction_at = date_trunc('second', last_interaction_at);

ALTER TABLE pets
    ADD CONSTRAINT chk_pets_base_hunger_range CHECK (base_hunger BETWEEN 0 AND 100),
    ADD CONSTRAINT chk_pets_base_mood_range CHECK (base_mood BETWEEN 0 AND 100),
    ADD CONSTRAINT chk_pets_level_positive CHECK (level >= 1),
    ADD CONSTRAINT chk_pets_xp_non_negative CHECK (xp >= 0),
    ADD CONSTRAINT chk_pets_action_seq_non_negative CHECK (action_seq >= 0);

CREATE TABLE processed_pet_operations (
    operation_id UUID NOT NULL,
    user_id UUID NOT NULL,
    processed_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    PRIMARY KEY (operation_id),
    CONSTRAINT fk_processed_pet_operations_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_processed_pet_operations_user_processed
    ON processed_pet_operations (user_id, processed_at DESC);