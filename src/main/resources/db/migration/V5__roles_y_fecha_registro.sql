-- Alineación incremental con el esquema de Ambientar-Proyecto.
-- Los usuarios actuales pertenecen a clientes; se conservan como CLIENTE.

ALTER TABLE usuarios
    ADD COLUMN rol VARCHAR(10) NOT NULL DEFAULT 'CLIENTE';

ALTER TABLE usuarios
    ADD CONSTRAINT ck_usuario_rol
        CHECK (rol IN ('CLIENTE', 'EJECUTIVO'));

CREATE TABLE usuario_cambios_rol (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id),
    rol_anterior VARCHAR(10) NOT NULL
        CHECK (rol_anterior IN ('CLIENTE', 'EJECUTIVO')),
    rol_nuevo VARCHAR(10) NOT NULL
        CHECK (rol_nuevo IN ('CLIENTE', 'EJECUTIVO')),
    asignado_por VARCHAR(100) NOT NULL,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- No se inventa la fecha de registro para clientes que ya existían.
ALTER TABLE clientes
    ADD COLUMN fecha_registro TIMESTAMP;

ALTER TABLE clientes
    ALTER COLUMN fecha_registro SET DEFAULT CURRENT_TIMESTAMP;

CREATE INDEX idx_cliente_fecha_registro
    ON clientes(fecha_registro, id);
