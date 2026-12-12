ALTER TABLE sourceanticheatvolt_accounts
    ADD COLUMN creation_time TIMESTAMP NOT NULL DEFAULT NOW();
