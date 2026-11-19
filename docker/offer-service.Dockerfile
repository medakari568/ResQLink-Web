FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY offer-service/pom.xml .
COPY offer-service/src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/offer-service-*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
