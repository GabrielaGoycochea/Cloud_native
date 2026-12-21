# Plataforma de venta de entradas · Grupo 13

Sistema de microservicios con **Spring Boot**, colas **RabbitMQ**, base de datos **PostgreSQL**, almacenamiento en **AWS (EFS y S3)**, autenticación con **Azure AD B2C** (IDaaS), endpoints publicados en **AWS API Gateway** y despliegue automático con **GitHub Actions** y **Docker** en una EC2.

---

## 1. Arquitectura

| Microservicio | Carpeta | Puerto | Función |
|---|---|---|---|
| Productor | `eventos-service/` | 8080 | Eventos, compras, tickets y resúmenes. Publica los mensajes en las colas y guarda los PDF en EFS y S3 |
| Consumidor | `ticket-consumer/` | 8081 | Endpoints que leen las colas y guardan los datos en PostgreSQL |

| Contenedor de apoyo | Puertos | Función |
|---|---|---|
| `rabbitmq` | 5672 (AMQP), 15672 (consola) | Colas `boletas.queue`, `tickets.cola1` (tickets correctos) y `tickets.cola2` (errores) |
| `postgres-db` | 5432 | Base de datos `eventos_db` |

**Flujos**

- **Boletas:** `POST /api/compras` publica la boleta en `boletas.queue` → `POST /api/boletas/consumir` la guarda en `resumenes_compra`.
- **Tickets:** `POST /api/tickets/generar` crea el PDF (EFS), lo sube a S3 y publica en `tickets.cola1` → `POST /api/cola-tickets/consumir` lo guarda en `tickets_procesados`.
- **Errores:** si falla la generación, la publicación o el guardado, el mensaje va a `tickets.cola2` con su origen y el motivo.

## 2. Estructura del repositorio

```
.github/workflows/deploy.yml   workflow de despliegue (GitHub Actions)
eventos-service/               microservicio productor
ticket-consumer/               microservicio consumidor
scripts/postgres/              scripts SQL de la base de datos PostgreSQL
postman/                       colecciones de pruebas
```

## 3. Requisitos previos

- Cuenta de **AWS** con una EC2 (Linux) con Docker instalado, un bucket de S3 y una IP elástica.
- Cuenta de **Docker Hub** y un token de acceso.
- Tenant de **Azure AD B2C** con la aplicación registrada, el flujo de usuario, el atributo `roles` y dos usuarios (`ADMIN` y `DESCARGA`).
- **API Gateway** (HTTP API) con las rutas y el autorizador JWT.
- Para ejecutar en local: Docker Desktop, JDK 17 y Maven 3.9.

## 4. Despliegue paso a paso (EC2 + GitHub Actions)

1. **Security Group de la EC2.** Abrir los puertos TCP **22**, **8080**, **8081**, **5672** y **15672**.
2. **Carpeta de EFS.** En la EC2: `mkdir -p /home/ec2-user/efs`.
3. **Secrets del repositorio.** En GitHub: *Settings > Secrets and variables > Actions > New repository secret*:

   | Secret | Uso |
   |---|---|
   | `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN` | Publicar y descargar las imágenes |
   | `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN` | Credenciales de AWS del productor (S3). Se renuevan cuando vencen |
   | `EC2_SSH_KEY` | Llave privada para conectarse por SSH |
   | `USER_SERVER`, `EC2_HOST` | Usuario y dirección de la EC2 |

4. **Desplegar.** Hacer `git push` a la rama `main`. El workflow construye las dos imágenes, las publica en Docker Hub y, por SSH, crea la red `eventos-net`, levanta `postgres-db` y `rabbitmq`, y reemplaza los contenedores `eventos-service` y `ticket-consumer`.
5. **Verificar.** En *Actions* el workflow debe terminar en verde. En la EC2:

   ```bash
   sudo docker ps                          # 4 contenedores en Up
   sudo docker logs eventos-service --tail 20    # Started EventosApplication
   sudo docker logs ticket-consumer --tail 20    # Started ConsumidorApplication
   ```

6. **Consola de RabbitMQ.** Abrir `http://<IP elástica>:15672` (usuario `admin`) y confirmar las tres colas en *Queues*.

> Las credenciales de AWS Academy caducan. Si fallan los tickets, actualizar los tres secrets de AWS y volver a ejecutar el workflow (*Actions > Re-run all jobs*).

## 5. Ejecución en local (opcional)

1. Crear la red y levantar las dependencias:

   ```bash
   docker network create eventos-net
   docker run -d --name postgres-db --network eventos-net -p 5432:5432 \
     -e POSTGRES_DB=eventos_db -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=secretpostgres postgres:15
   docker run -d --name rabbitmq --network eventos-net -p 5672:5672 -p 15672:15672 \
     -e RABBITMQ_DEFAULT_USER=admin -e RABBITMQ_DEFAULT_PASS=secretrabbit rabbitmq:3-management
   ```

2. Productor (en `eventos-service/`), sobrescribiendo las direcciones con variables de entorno:

   ```bash
   export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/eventos_db
   export SPRING_RABBITMQ_HOST=localhost
   export EFS_PATH=./efs
   export AWS_ACCESS_KEY_ID=... AWS_SECRET_ACCESS_KEY=... AWS_SESSION_TOKEN=...
   mvn spring-boot:run
   ```

3. Consumidor (en `ticket-consumer/`):

   ```bash
   export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/eventos_db
   export SPRING_RABBITMQ_HOST=localhost
   mvn spring-boot:run
   ```

En PowerShell se usa `$env:NOMBRE="valor"` en lugar de `export`.

## 6. Seguridad y roles

Los dos microservicios son servidores de recursos OAuth2: validan el token JWT de Azure AD B2C (propiedades `spring.security.oauth2.resourceserver.jwt.*` de cada `application.properties`). El rol viaja en el claim `extension_roles`.

| Rol | Puede usar | No puede usar |
|---|---|---|
| `ADMIN` | Todos los endpoints, excepto descargar tickets | Descargar tickets (403) |
| `DESCARGA` | Solo `GET /api/tickets/{id}/descargar`, `/evento/{id}/descargar` y `/usuario/{id}/descargar` | Cualquier otro endpoint (403) |

Sin token, todos los endpoints responden 401. El emisor (`issuer`) y la audiencia (`audience`) deben ser los mismos en `application.properties`, en el autorizador del API Gateway y en los tokens usados en las pruebas.

## 7. API Gateway

Todas las rutas llevan el autorizador JWT. Las rutas del productor apuntan a `http://<IP elástica>:8080` y las del consumidor a `http://<IP elástica>:8081`, con la misma ruta y los mismos parámetros. Después de cada cambio se presiona *Implementar* en la etapa `Dev`.

| Microservicio | Rutas |
|---|---|
| Productor (8080) | `/api/eventos`, `/api/eventos/{id}`, `/api/compras`, `/api/resumenes/{id}`, `/api/resumenes/{id}/archivo`, `/api/resumenes/{id}/s3`, `/api/tickets`, `/api/tickets/generar`, `/api/tickets/{id}`, `/api/tickets/{id}/subir-s3`, `/api/tickets/reportes/eventos/{eventoId}`, y las tres rutas de descarga |
| Consumidor (8081) | `POST /api/boletas/consumir`, `GET /api/boletas`, `POST /api/cola-tickets/consumir`, `GET /api/cola-tickets/procesados`, `GET /api/cola-tickets/estado` |

## 8. Modificar y eliminar tickets

- `PUT /api/tickets/{id}`: valida los datos (400 si son inválidos, 404 si no existe) y actualiza en el orden **EFS → S3 → base de datos**. Si falla una etapa, el mensaje lo indica: `[ETAPA EFS]`, `[ETAPA S3]` o `[ETAPA BD]`.
- `DELETE /api/tickets/{id}`: elimina en S3, **verifica con una consulta HEAD que el objeto ya no existe**, y luego borra en EFS y en la base de datos. La respuesta detalla cada etapa. Además se comprueba a mano en la consola de S3.

## 9. Base de datos

Las tablas se crean solas al iniciar los microservicios (`spring.jpa.hibernate.ddl-auto=update`). Los scripts equivalentes están en `scripts/postgres/`:

| Archivo | Contenido |
|---|---|
| `01_schema.sql` | Creación de las tablas |
| `02_datos_iniciales.sql` | Evento de ejemplo |
| `03_consultas_verificacion.sql` | Consultas de verificación y limpieza |

```bash
sudo docker exec -i postgres-db psql -U postgres -d eventos_db < scripts/postgres/01_schema.sql
```

## 10. Pruebas con Postman

1. Importar `postman/Semana8_Colas_Roles_Gateway.postman_collection.json` (también está la colección original de la semana 7 en `postman/Postman-s7/`).
2. Completar las variables: `base_url` (Invoke URL del API Gateway, sin barra final), `token_admin` y `token_descarga` (tokens de los usuarios con cada rol).
3. Cambiar `ticketCod1` y `ticketCod2` por códigos que no se hayan usado.
4. Ejecutar en orden:

   | Carpeta | Qué prueba |
   |---|---|
   | 0. Preparación | Eventos y estado inicial de las colas |
   | 1. Boletas | Compras, consumo de `boletas.queue` y listado |
   | 2. Tickets (cola 1) | Generar tickets, consumir la cola 1 y listar lo guardado |
   | 3. Error (cola 2) | Código repetido: el ticket va a `tickets.cola2` |
   | 4. Roles | Descargas con `DESCARGA` y 403 con `ADMIN` |
   | 5. Gestión de tickets | Reportes, modificar (200, 400, 404) y eliminar con verificación |
   | 6. Seguridad | Llamadas sin token (401) |

5. Ver el resultado en la consola de RabbitMQ (`http://<IP elástica>:15672`), en la consola de S3 y en la base de datos:

   ```bash
   sudo docker exec postgres-db psql -U postgres -d eventos_db -c "SELECT * FROM tickets_procesados;"
   ```

## 11. Limpiar el ambiente para volver a empezar

```bash
sudo docker exec postgres-db psql -U postgres -d eventos_db -c "TRUNCATE tickets_procesados, resumenes_compra RESTART IDENTITY;"
sudo docker exec postgres-db psql -U postgres -d eventos_db -c "DELETE FROM tickets;"
sudo rm -rf /home/ec2-user/efs/*
```

Las colas se vacían desde la consola de RabbitMQ con *Purge Messages* (no usar *Delete*) y los objetos de prueba se borran desde la consola de S3.

## 12. Problemas frecuentes

| Síntoma | Causa probable | Solución |
|---|---|---|
| 401 en todas las llamadas | Token vencido o de otro tenant | Obtener un token nuevo; revisar `iss` y `aud` en jwt.ms |
| 403 | El rol del token no corresponde | `ADMIN` para todo menos descargar; `DESCARGA` solo para descargar |
| 500 con `[ETAPA S3]` o al generar un ticket | Credenciales de AWS vencidas | Actualizar los secrets y volver a ejecutar el workflow |
| 500 con `[ETAPA EFS]` | Permisos de la carpeta | `sudo chmod -R 777 /home/ec2-user/efs` |
| 500 al generar con un código ya usado | Es el error esperado | El ticket queda en `tickets.cola2` |
| 502, 503 o 504 desde el gateway | Contenedor caído o puerto cerrado | `sudo docker ps`, reiniciar el contenedor y revisar el Security Group |
| Faltan colas en RabbitMQ | Se borraron | Reiniciar los microservicios y llamar a `GET /api/cola-tickets/estado`, o crearlas como *Durable* |

## 13. Documentación

El paso a paso de la configuración de Azure AD B2C (IDaaS), AWS API Gateway (API Manager) y RabbitMQ (colas) está en el documento de Word entregado junto con este repositorio.
