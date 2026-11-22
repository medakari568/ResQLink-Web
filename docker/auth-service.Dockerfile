FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY auth-service/pom.xml .
COPY auth-service/src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/auth-service-*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
