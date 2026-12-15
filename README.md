# Final Project: Library Management & Book Lending Microservice

Final Project: Library Management and Book Lending microservice — 4 PostgreSQL tables (Exposed), JWT RBAC, Caffeine caching, atomic borrow/return, Docker and CI/CD. Part of the Basics of Backend Development in Kotlin course.

## Stack

- Kotlin 2.4.20 · Gradle 9.6.0 · JDK 25 (JVM 21 bytecode target)
- Author: El-Matador1

## Build & Test

```bash
./gradlew build                # compile + run all tests
./gradlew test jacocoTestReport  # tests + coverage (build/reports/jacoco)
```

## Run

```bash
./gradlew run        # starts the Ktor server on http://localhost:8080
```

## Docker

```bash
docker compose up --build
curl http://localhost:8080/health
```

## Course

This project is part of the **Basics of Backend Development in Kotlin** course (12 laboratory works + final project). The combined monorepo is available at https://github.com/El-Matador1/backend-course.
