FROM eclipse-temurin:17-jre
WORKDIR /app

# Crear el directorio EFS antes de ejecutar la aplicación
RUN mkdir -p /app/efs

COPY target/eventos-service-1.0.0.jar app.jar
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]