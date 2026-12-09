-- El rol EJECUTIVO no concede por sí solo capacidades administrativas.
ALTER TABLE usuarios ADD COLUMN permiso_edicion_clientes BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE usuarios ADD COLUMN permiso_historial_ajeno BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE usuarios ADD COLUMN permiso_consulta_clientes BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE usuarios ADD COLUMN permiso_restablecimiento BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE usuarios ADD COLUMN permiso_gestion_roles BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE clientes ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE gestion_control (
    id INTEGER PRIMARY KEY CHECK (id = 1)
);
INSERT INTO gestion_control(id) VALUES (1);

CREATE TABLE auditoria_eventos (
    id BIGSERIAL PRIMARY KEY,
    actor_usuario_id BIGINT NOT NULL REFERENCES usuarios(id),
    accion VARCHAR(60) NOT NULL,
    objetivo_tipo VARCHAR(30) NOT NULL,
    objetivo_id BIGINT,
    resultado VARCHAR(20) NOT NULL,
    folio UUID,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_auditoria_actor ON auditoria_eventos(actor_usuario_id, creado_en DESC);
CREATE INDEX ix_auditoria_objetivo ON auditoria_eventos(objetivo_tipo, objetivo_id, creado_en DESC);
