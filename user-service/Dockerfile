
# =====================================
# Stage 1: Build application
# =====================================
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests package

# =====================================
# Stage 2: Run application
# =====================================
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd -r spring && useradd -r -g spring spring

COPY --from=builder /app/target/*.jar app.jar

RUN chown -R spring:spring /app

USER spring

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
