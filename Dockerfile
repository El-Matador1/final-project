# Build stage
FROM gradle:9.6.0-jdk25 AS build
WORKDIR /app
COPY . .
RUN gradle jar --no-daemon

# Run stage
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/build/libs/final-project.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
