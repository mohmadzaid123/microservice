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
    ./gradlew :config-server:dependencies --no-daemon -q || true

COPY config-server/src ./config-server/src
RUN ./gradlew :config-server:bootJar --no-daemon -x test

FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache curl && \
    addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
USER appuser
COPY --from=builder /workspace/config-server/build/libs/*.jar app.jar
EXPOSE 8888
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
