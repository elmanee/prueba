-- Libro ficticio aislado: ninguna operación de esta migración modifica cuentas.saldo.
CREATE TABLE simulacion_saldos (
    cuenta_id BIGINT PRIMARY KEY REFERENCES cuentas(id),
    contabilizado NUMERIC(19, 2) NOT NULL DEFAULT 0 CHECK (contabilizado >= 0),
    reservado NUMERIC(19, 2) NOT NULL DEFAULT 0,
    CONSTRAINT ck_simulacion_saldos_reservado
        CHECK (reservado >= 0 AND contabilizado >= reservado)
);

CREATE TABLE simulacion_pagos (
    id UUID PRIMARY KEY,
    cliente_id BIGINT NOT NULL REFERENCES clientes(id),
    cuenta_id BIGINT NOT NULL REFERENCES simulacion_saldos(cuenta_id),
    idempotencia VARCHAR(128) NOT NULL,
    huella CHAR(64) NOT NULL,
    id_servicio VARCHAR(50) NOT NULL,
    id_producto VARCHAR(50) NOT NULL,
    destino_ultimos4 VARCHAR(4) NOT NULL,
    monto NUMERIC(19, 2) NOT NULL CHECK (monto > 0),
    escenario VARCHAR(24) NOT NULL CHECK (escenario IN ('EXITO', 'RECHAZO', 'TIMEOUT_APLICADO', 'TIMEOUT_NO_APLICADO')),
    estado VARCHAR(16) NOT NULL CHECK (estado IN ('RESERVADO', 'UNKNOWN', 'CAPTURADO', 'FALLIDO')),
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_simulacion_cliente_idempotencia UNIQUE (cliente_id, idempotencia)
);

CREATE TABLE simulacion_outbox (
    pago_id UUID PRIMARY KEY REFERENCES simulacion_pagos(id),
    estado VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (estado IN ('PENDING', 'DONE'))
);

CREATE TABLE simulacion_movimientos (
    id BIGSERIAL PRIMARY KEY,
    cuenta_id BIGINT NOT NULL REFERENCES simulacion_saldos(cuenta_id),
    pago_id UUID REFERENCES simulacion_pagos(id),
    tipo VARCHAR(16) NOT NULL CHECK (tipo IN ('FONDEO', 'RESERVA', 'CAPTURA', 'LIBERACION')),
    monto NUMERIC(19, 2) NOT NULL CHECK (monto > 0),
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_simulacion_movimiento_pago_tipo UNIQUE (pago_id, tipo)
);

CREATE TABLE simulacion_eventos (
    id BIGSERIAL PRIMARY KEY,
    pago_id UUID NOT NULL REFERENCES simulacion_pagos(id),
    estado VARCHAR(16) NOT NULL,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE simulacion_proveedor (
    pago_id UUID PRIMARY KEY REFERENCES simulacion_pagos(id),
    aplicado BOOLEAN NOT NULL,
    monto NUMERIC(19, 2) NOT NULL CHECK (monto > 0)
);

CREATE INDEX idx_simulacion_outbox_estado ON simulacion_outbox(estado);
CREATE INDEX idx_simulacion_pagos_cuenta_fecha ON simulacion_pagos(cuenta_id, creado_en DESC);
CREATE INDEX idx_simulacion_eventos_pago_fecha ON simulacion_eventos(pago_id, creado_en);
