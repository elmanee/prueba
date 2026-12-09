ALTER TABLE usuario_desafios_otp
    ADD COLUMN plataforma VARCHAR(10) NOT NULL DEFAULT 'WEB',
    ADD COLUMN reenvios INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN token_confirmacion_hash VARCHAR(100),
    ADD COLUMN confirmacion_expira_en TIMESTAMP WITH TIME ZONE;

ALTER TABLE usuario_sesiones_activas
    ADD COLUMN plataforma VARCHAR(10) NOT NULL DEFAULT 'WEB',
    ADD COLUMN expira_en TIMESTAMP WITH TIME ZONE;

UPDATE usuario_sesiones_activas
   SET expira_en = creado_en + INTERVAL '5 minutes'
 WHERE expira_en IS NULL;

ALTER TABLE usuario_sesiones_activas ALTER COLUMN expira_en SET NOT NULL;
ALTER TABLE usuarios ADD COLUMN permiso_fondeo_demo BOOLEAN NOT NULL DEFAULT FALSE;
