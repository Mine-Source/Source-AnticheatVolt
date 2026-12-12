ALTER TABLE sourceanticheatvolt_bans_log
    ADD COLUMN execution_time TIMESTAMP NULL DEFAULT NULL,
    ADD COLUMN revocation_time TIMESTAMP NULL DEFAULT NULL;
