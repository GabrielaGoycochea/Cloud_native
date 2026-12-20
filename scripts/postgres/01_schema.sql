-- =====================================================================
-- Esquema de la base de datos eventos_db (PostgreSQL 15)
-- La aplicacion crea estas tablas sola al iniciar (spring.jpa.hibernate.ddl-auto=update).
-- Este script es la referencia equivalente, por si se quiere crear a mano.
-- Los nombres de columna corresponden a los que genera Hibernate; verificar con \d <tabla>.
-- =====================================================================

-- Propiedad de eventos-service (productor)
CREATE TABLE IF NOT EXISTS eventos (
    id      BIGSERIAL PRIMARY KEY,
    nombre  VARCHAR(255),
    fecha   DATE,
    precio  NUMERIC(38,2)
);

CREATE TABLE IF NOT EXISTS compras (
    id              BIGSERIAL PRIMARY KEY,
    evento_id       BIGINT REFERENCES eventos(id),
    cantidad        INTEGER,
    precio_unitario NUMERIC(38,2),
    precio_total    NUMERIC(38,2)
);

CREATE TABLE IF NOT EXISTS tickets (
    id              BIGSERIAL PRIMARY KEY,
    codigo_ticket   VARCHAR(255) NOT NULL UNIQUE,
    evento_id       VARCHAR(255) NOT NULL,
    usuario_id      VARCHAR(255) NOT NULL,
    precio          NUMERIC(38,2),
    estado          VARCHAR(255),          -- RESERVADO, PAGADO, CANCELADO
    ruta_efs        VARCHAR(255),
    s3key           VARCHAR(255),
    fecha_creacion  TIMESTAMP
);

-- Propiedad de ticket-consumer (consumidor)
CREATE TABLE IF NOT EXISTS resumenes_compra (
    id               BIGSERIAL PRIMARY KEY,
    numero_resumen   BIGINT,
    evento           VARCHAR(255),
    cantidad         INTEGER,
    precio_unitario  NUMERIC(38,2),
    precio_total     NUMERIC(38,2),
    fecha_recepcion  TIMESTAMP
);

-- Tabla nueva de la Semana 8: tickets leidos desde tickets.cola1
CREATE TABLE IF NOT EXISTS tickets_procesados (
    id               BIGSERIAL PRIMARY KEY,
    codigo_ticket    VARCHAR(255),
    evento_id        VARCHAR(255),
    usuario_id       VARCHAR(255),
    precio           NUMERIC(38,2),
    estado           VARCHAR(255),
    s3_key           VARCHAR(255),
    fecha_creacion   TIMESTAMP,
    fecha_recepcion  TIMESTAMP
);
