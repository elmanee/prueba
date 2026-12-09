CREATE TABLE restablecimientos_password (
    id UUID PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expira_en TIMESTAMP WITH TIME ZONE NOT NULL,
    intentos INTEGER NOT NULL DEFAULT 0,
    usado BOOLEAN NOT NULL DEFAULT FALSE,
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_restablecimientos_usuario_fecha
    ON restablecimientos_password(usuario_id, creado_en DESC);

CREATE TABLE restablecimiento_solicitudes (
    correo_hash CHAR(64) NOT NULL,
    origen_hash CHAR(64) NOT NULL,
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_restablecimiento_solicitudes_ventana
    ON restablecimiento_solicitudes(correo_hash, origen_hash, creado_en DESC);
