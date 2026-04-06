# Pre-built JAR approach — build runs on the host (./gradlew bootJar),
# Docker only packages the already-built artifact.
# This avoids Gradle download inside the container (SSL/proxy issues)
# and produces a faster, smaller image.
FROM eclipse-temurin:17-jre
WORKDIR /app

# Non-root user for security
RUN groupadd -r appgroup && useradd -r -g appgroup appuser
USER appuser

# The JAR must be built on the host before docker compose build:
#   ./gradlew bootJar
COPY build/libs/*-SNAPSHOT.jar app.jar

EXPOSE 8090

ENTRYPOINT ["java", "-jar", "app.jar"]
