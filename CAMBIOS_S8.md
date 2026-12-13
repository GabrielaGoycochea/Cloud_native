# Arquitectura S8: dos microservicios independientes (todo sobre PostgreSQL)

| Componente | Carpeta | Puerto | Responsabilidad |
|---|---|---|---|
| PRODUCTOR (eventos-service) | eventos-service/ | 8080 | REST de eventos, compras, tickets y resumenes. Publica boletas en boletas.queue; publica tickets en cola 1 (tickets.cola1) y, si falla, en cola 2 (tickets.cola2) |
| CONSUMIDOR (ticket-consumer) | ticket-consumer/ | 8081 | /api/boletas/consumir -> RESUMENES_COMPRA. /api/cola-tickets/consumir -> TICKETS_PROCESADOS (tabla nueva). Si falla, a cola 2 |

Cada servicio tiene su pom.xml, Dockerfile, jar, contenedor y seguridad JWT (Azure AD B2C). Solo comparten RabbitMQ, PostgreSQL (cada uno con sus tablas) y el contrato JSON de los mensajes.

Roles (claim extension_roles): DESCARGA -> solo endpoints de descarga de tickets; ADMIN -> el resto.

API Gateway: /api/** -> EC2:8080, excepto /api/boletas/** y /api/cola-tickets/** -> EC2:8081 (abrir 8081 en el Security Group).
No hay secrets nuevos: el consumidor usa el mismo Postgres y RabbitMQ.
