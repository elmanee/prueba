-- Comprobante durable para los pagos simulados que llegan a un estado terminal.
CREATE TABLE simulacion_tickets (
    pago_id UUID PRIMARY KEY REFERENCES simulacion_pagos(id),
    cliente_id BIGINT NOT NULL REFERENCES clientes(id),
    folio UUID NOT NULL UNIQUE,
    resultado VARCHAR(16) NOT NULL CHECK (resultado IN ('CAPTURADO', 'FALLIDO')),
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_simulacion_tickets_cliente_fecha
    ON simulacion_tickets(cliente_id, creado_en DESC);
