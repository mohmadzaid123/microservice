# syntax=docker/dockerfile:1
FROM eclipse-temurin:17-jdk-alpine AS builder
WORKDIR /workspace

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
    ./gradlew :prescription-service:dependencies --no-daemon -q || true

COPY prescription-service/src ./prescription-service/src
RUN ./gradlew :prescription-service:bootJar --no-daemon -x test

FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache curl && \
    addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
USER appuser
COPY --from=builder /workspace/prescription-service/build/libs/*.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
