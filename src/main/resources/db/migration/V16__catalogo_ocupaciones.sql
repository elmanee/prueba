CREATE TABLE cat_ocupaciones (
    id SMALLINT PRIMARY KEY,
    descripcion VARCHAR(60) NOT NULL UNIQUE,
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO cat_ocupaciones (id, descripcion) VALUES
    (1, 'Administración'),
    (2, 'Agricultura y ganadería'),
    (3, 'Comercio'),
    (4, 'Construcción'),
    (5, 'Docencia'),
    (6, 'Estudiante'),
    (7, 'Hogar'),
    (8, 'Ingeniería'),
    (9, 'Manufactura'),
    (10, 'Salud'),
    (11, 'Servicios'),
    (12, 'Tecnología'),
    (13, 'Transporte'),
    (14, 'Otro'),
    (15, 'Diseñadora'),
    (16, 'Ingeniero'),
    (17, 'Docente'),
    (18, 'Comerciante'),
    (19, 'Analista'),
    (20, 'Administrador'),
    (21, 'Contadora'),
    (22, 'Técnico'),
    (23, 'Empleado'),
    (24, 'Independiente');
