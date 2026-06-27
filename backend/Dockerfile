# Fase de Construcción
FROM maven:3.9.6-eclipse-temurin-17-alpine AS build
WORKDIR /app

# Copiar el POM y descargar dependencias
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copiar el código fuente y compilar
COPY src ./src
RUN mvn package -DskipTests -B

# Fase de Ejecución
FROM eclipse-temurin:17-jre-alpine

# Agregar grupo y usuario no-root por seguridad
RUN addgroup -S spring && adduser -S spring -G spring

# Usar el usuario creado para las siguientes operaciones
USER spring:spring
WORKDIR /app

# Copiar el artefacto construido desde la fase anterior con los permisos adecuados
COPY --from=build --chown=spring:spring /app/target/*.jar app.jar

# Puerto expuesto por la aplicación (según application.properties)
EXPOSE 4000

# Comando de arranque
ENTRYPOINT ["java", "-jar", "app.jar"]
