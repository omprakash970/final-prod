# syntax=docker/dockerfile:1 
FROM maven:3-eclipse-temurin-25 AS build 
ARG SERVICE_DIR 
WORKDIR /app 
COPY ${SERVICE_DIR}/pom.xml . 
COPY ${SERVICE_DIR}/src ./src 
RUN --mount=type=cache,target=/root/.m2 mvn clean package -DskipTests -B -Dmaven.wagon.http.retryHandler.count=5 
FROM eclipse-temurin:25-jre 
WORKDIR /app 
COPY --from=build /app/target/*.jar app.jar 
ENTRYPOINT ["java", "-jar", "app.jar"]
