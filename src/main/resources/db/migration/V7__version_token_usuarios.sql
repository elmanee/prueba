-- Versión persistente para invalidar JWT anteriores al cambio de credenciales o rol.
ALTER TABLE usuarios
    ADD COLUMN version_token BIGINT NOT NULL DEFAULT 0;
