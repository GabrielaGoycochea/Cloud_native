# Plataforma de venta de entradas - Grupo 13 (Desarrollo Cloud Native, EFT)

Sistema de microservicios Spring Boot con colas RabbitMQ, almacenamiento en AWS S3,
autenticacion con Azure AD B2C (IDaaS) y endpoints publicados en AWS API Gateway.

| Microservicio | Carpeta | Puerto | Funcion |
|---|---|---|---|
| BFF | `bff-service/` | 8082 | Unico punto de entrada del frontend. Orquesta las llamadas al productor y al consumidor |
| Productor | `eventos-service/` | 8080 | Eventos, compras, tickets y resumenes. Publica en las colas |
| Consumidor | `ticket-consumer/` | 8081 | Consume las colas y guarda en la base de datos |

Infraestructura en Docker: `rabbitmq` (colas `boletas.queue`, `tickets.cola1`, `tickets.cola2`) y `postgres-db`.

## Estructura
```
.github/workflows/deploy.yml   pipeline CI/CD (GitHub Actions)
bff-service/                   BFF
eventos-service/               productor
ticket-consumer/               consumidor
scripts/postgres/              scripts SQL de la base de datos PostgreSQL
postman/                       colecciones de pruebas
```

## Roles (claim `extension_roles` del token de Azure AD B2C)
- `ADMIN`: todos los endpoints, excepto descargar tickets.
- `DESCARGA`: solo los endpoints de descarga de tickets.

## Secrets de GitHub requeridos
`DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`, `EC2_SSH_KEY`, `USER_SERVER`, `EC2_HOST`.

## Ejecucion local
Ver la guia de documentacion (Word) incluida en la entrega. Resumen: levantar `postgres-db` y `rabbitmq` con Docker
y ejecutar `mvn spring-boot:run` en cada microservicio, sobreescribiendo las URLs con variables de entorno
(`SPRING_DATASOURCE_URL`, `SPRING_RABBITMQ_HOST`, `SERVICIOS_PRODUCTOR_URL`, `SERVICIOS_CONSUMIDOR_URL`).
