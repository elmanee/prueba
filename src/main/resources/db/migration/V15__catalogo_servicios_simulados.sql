-- Catálogo de demostración. Ningún producto contacta a un proveedor real.
CREATE TABLE IF NOT EXISTS simulacion_productos (
    id_servicio VARCHAR(50) NOT NULL,
    id_producto VARCHAR(50) PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(240) NOT NULL,
    categoria VARCHAR(32) NOT NULL,
    destino VARCHAR(16) NOT NULL CHECK (destino IN ('REFERENCIA', 'TELEFONO')),
    monto_minimo NUMERIC(19, 2) NOT NULL CHECK (monto_minimo >= 1),
    monto_maximo NUMERIC(19, 2) NOT NULL CHECK (monto_maximo >= monto_minimo),
    monto_fijo NUMERIC(19, 2),
    disponible BOOLEAN NOT NULL DEFAULT TRUE,
    actualizado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_simulacion_producto_monto_fijo CHECK (
        monto_fijo IS NULL OR (monto_fijo >= monto_minimo AND monto_fijo <= monto_maximo)
    ),
    CONSTRAINT ck_simulacion_producto_servicio UNIQUE (id_servicio, id_producto)
);

CREATE INDEX IF NOT EXISTS idx_simulacion_productos_disponibles
    ON simulacion_productos(categoria, nombre) WHERE disponible = TRUE;

INSERT INTO simulacion_productos
    (id_servicio, id_producto, nombre, descripcion, categoria, destino,
     monto_minimo, monto_maximo, monto_fijo, disponible)
VALUES
    ('CFE', 'CFE-RECIBO', 'CFE · Electricidad', 'Pago ficticio de recibo de luz. Usa una referencia SIM de demostración.', 'ELECTRICIDAD', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('SACMEX', 'SACMEX-RECIBO', 'SACMEX · Agua CDMX', 'Pago ficticio de agua de la Ciudad de México.', 'AGUA', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('SIAPA', 'SIAPA-RECIBO', 'SIAPA · Agua Guadalajara', 'Pago ficticio de agua de la zona metropolitana de Guadalajara.', 'AGUA', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('AYD-MTY', 'AYD-MTY-RECIBO', 'Agua y Drenaje · Monterrey', 'Pago ficticio de agua y drenaje de Monterrey.', 'AGUA', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('JAPAY', 'JAPAY-RECIBO', 'JAPAY · Agua Mérida', 'Pago ficticio de agua potable de Mérida.', 'AGUA', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('NATURGY', 'NATURGY-RECIBO', 'Naturgy · Gas natural', 'Pago ficticio de recibo de gas natural.', 'GAS', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('TELMEX', 'TELMEX-RECIBO', 'Telmex · Internet y teléfono', 'Pago ficticio de servicio de internet y telefonía fija.', 'INTERNET', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('TOTALPLAY', 'TOTALPLAY-RECIBO', 'Totalplay · Internet', 'Pago ficticio de servicio de internet y televisión.', 'INTERNET', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('IZZI', 'IZZI-RECIBO', 'izzi · Internet y televisión', 'Pago ficticio de servicio de internet y televisión.', 'INTERNET', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('MEGACABLE', 'MEGACABLE-RECIBO', 'Megacable · Internet', 'Pago ficticio de internet y televisión por cable.', 'INTERNET', 'REFERENCIA', 50, 10000, NULL, TRUE),
    ('TELCEL', 'TELCEL-50', 'Telcel · Recarga $50', 'Recarga telefónica ficticia; no se contacta a Telcel.', 'TELEFONÍA', 'TELEFONO', 50, 50, 50, TRUE),
    ('TELCEL', 'TELCEL-100', 'Telcel · Recarga $100', 'Recarga telefónica ficticia; no se contacta a Telcel.', 'TELEFONÍA', 'TELEFONO', 100, 100, 100, TRUE),
    ('TELCEL', 'TELCEL-200', 'Telcel · Recarga $200', 'Recarga telefónica ficticia; no se contacta a Telcel.', 'TELEFONÍA', 'TELEFONO', 200, 200, 200, TRUE),
    ('ATT', 'ATT-50', 'AT&T · Recarga $50', 'Recarga telefónica ficticia; no se contacta a AT&T.', 'TELEFONÍA', 'TELEFONO', 50, 50, 50, TRUE),
    ('ATT', 'ATT-100', 'AT&T · Recarga $100', 'Recarga telefónica ficticia; no se contacta a AT&T.', 'TELEFONÍA', 'TELEFONO', 100, 100, 100, TRUE),
    ('MOVISTAR', 'MOVISTAR-50', 'Movistar · Recarga $50', 'Recarga telefónica ficticia; no se contacta a Movistar.', 'TELEFONÍA', 'TELEFONO', 50, 50, 50, TRUE),
    ('MOVISTAR', 'MOVISTAR-100', 'Movistar · Recarga $100', 'Recarga telefónica ficticia; no se contacta a Movistar.', 'TELEFONÍA', 'TELEFONO', 100, 100, 100, TRUE),
    ('UNEFON', 'UNEFON-50', 'Unefon · Recarga $50', 'Recarga telefónica ficticia; no se contacta a Unefon.', 'TELEFONÍA', 'TELEFONO', 50, 50, 50, TRUE),
    ('UNEFON', 'UNEFON-100', 'Unefon · Recarga $100', 'Recarga telefónica ficticia; no se contacta a Unefon.', 'TELEFONÍA', 'TELEFONO', 100, 100, 100, TRUE)
ON CONFLICT (id_producto) DO UPDATE SET
    id_servicio = EXCLUDED.id_servicio,
    nombre = EXCLUDED.nombre,
    descripcion = EXCLUDED.descripcion,
    categoria = EXCLUDED.categoria,
    destino = EXCLUDED.destino,
    monto_minimo = EXCLUDED.monto_minimo,
    monto_maximo = EXCLUDED.monto_maximo,
    monto_fijo = EXCLUDED.monto_fijo,
    disponible = EXCLUDED.disponible,
    actualizado_en = CURRENT_TIMESTAMP;
