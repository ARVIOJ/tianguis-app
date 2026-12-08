# Build en dos etapas: la primera compila myapp-domain + myapp-api con
# Maven (necesita ambos modulos porque myapp-api depende del jar de
# myapp-domain), la segunda solo copia el jar final a una imagen ligera.
#
# IMPORTANTE: el build context de este Dockerfile es la RAIZ del repo
# (ver docker-compose.yml: context: . / dockerfile: myapp-api/Dockerfile),
# no la carpeta myapp-api -- si no, no tendria acceso a myapp-domain.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY myapp-domain ./myapp-domain
COPY myapp-api ./myapp-api
RUN mvn -B -pl myapp-domain,myapp-api -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
COPY --from=build /build/myapp-api/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
