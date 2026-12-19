-- Consultas para comprobar el resultado de las pruebas
SELECT * FROM eventos;
SELECT * FROM compras;
SELECT * FROM tickets;
SELECT * FROM resumenes_compra;       -- llenada por POST /api/boletas/consumir
SELECT * FROM tickets_procesados;     -- llenada por POST /api/cola-tickets/consumir

-- Limpieza para volver a empezar (las colas se vacian desde la consola de RabbitMQ)
-- TRUNCATE tickets_procesados, resumenes_compra RESTART IDENTITY;
-- DELETE FROM tickets;
