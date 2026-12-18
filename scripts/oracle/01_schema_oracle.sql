-- =====================================================================
-- Equivalente en Oracle (19c / Autonomous Database) del esquema de postgres/01_schema.sql.
-- REFERENCIAL: la aplicacion entregada se conecta a PostgreSQL.
-- =====================================================================

CREATE TABLE eventos (
    id      NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre  VARCHAR2(255),
    fecha   DATE,
    precio  NUMBER(38,2)
);

CREATE TABLE compras (
    id              NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    evento_id       NUMBER REFERENCES eventos(id),
    cantidad        NUMBER(10),
    precio_unitario NUMBER(38,2),
    precio_total    NUMBER(38,2)
);

CREATE TABLE tickets (
    id              NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_ticket   VARCHAR2(255) NOT NULL UNIQUE,
    evento_id       VARCHAR2(255) NOT NULL,
    usuario_id      VARCHAR2(255) NOT NULL,
    precio          NUMBER(38,2),
    estado          VARCHAR2(255),
    ruta_efs        VARCHAR2(255),
    s3key           VARCHAR2(255),
    fecha_creacion  TIMESTAMP
);

CREATE TABLE resumenes_compra (
    id               NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    numero_resumen   NUMBER,
    evento           VARCHAR2(255),
    cantidad         NUMBER(10),
    precio_unitario  NUMBER(38,2),
    precio_total     NUMBER(38,2),
    fecha_recepcion  TIMESTAMP
);

CREATE TABLE tickets_procesados (
    id               NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_ticket    VARCHAR2(255),
    evento_id        VARCHAR2(255),
    usuario_id       VARCHAR2(255),
    precio           NUMBER(38,2),
    estado           VARCHAR2(255),
    s3_key           VARCHAR2(255),
    fecha_creacion   TIMESTAMP,
    fecha_recepcion  TIMESTAMP
);

INSERT INTO eventos (nombre, fecha, precio) VALUES ('Concierto Rock', DATE '2026-12-15', 25000);
COMMIT;
