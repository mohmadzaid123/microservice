# syntax=docker/dockerfile:1
# ----- Stage 1 — build the bootJar with the Gradle wrapper -----
FROM eclipse-temurin:17-jdk-alpine AS builder
WORKDIR /workspace

# Cache layer: Gradle wrapper + every module's build.gradle.
# Source-only changes don't invalidate this layer, so Gradle's local cache
# is reused on rebuilds.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY patient-service/build.gradle      ./patient-service/
COPY doctor-service/build.gradle       ./doctor-service/
COPY appointment-service/build.gradle  ./appointment-service/
COPY prescription-service/build.gradle ./prescription-service/
COPY notification-service/build.gradle ./notification-service/
COPY api-gateway/build.gradle          ./api-gateway/
COPY discovery-server/build.gradle     ./discovery-server/
COPY config-server/build.gradle        ./config-server/

RUN chmod +x ./gradlew && \
    ./gradlew :patient-service:dependencies --no-daemon -q || true

# Source — last layer in the build stage so it's the only one that
# rebuilds on a code change.
COPY patient-service/src ./patient-service/src

RUN ./gradlew :patient-service:bootJar --no-daemon -x test

# ----- Stage 2 — minimal runtime, non-root -----
FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache curl && \
    addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
USER appuser
COPY --from=builder /workspace/patient-service/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
