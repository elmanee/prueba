-- Datos impresos en comprobantes de demostración; el UPC es interno y no lo emite un proveedor.
CREATE SEQUENCE IF NOT EXISTS simulacion_upc_seq START WITH 154000000000001;

ALTER TABLE simulacion_tickets
    ADD COLUMN referencia_interna_upc VARCHAR(15) NOT NULL
        DEFAULT LPAD(nextval('simulacion_upc_seq')::TEXT, 15, '0');

CREATE UNIQUE INDEX IF NOT EXISTS ux_simulacion_tickets_referencia_upc
    ON simulacion_tickets(referencia_interna_upc);
