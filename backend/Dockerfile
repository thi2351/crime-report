# Default backend image = development (local evidence storage).
# Production: docker build -f Dockerfile.prod -t crime-report-backend:prod .

FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw
RUN ./mvnw dependency:go-offline -B
COPY src ./src
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

ENV SPRING_PROFILES_ACTIVE=local \
    APP_EVIDENCE_STORAGE_MODE=local \
    APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH=/data/evidence \
    APP_EVIDENCE_STORAGE_LOCAL_PUBLIC_BASE_URL=http://localhost:8080

RUN mkdir -p /data/evidence && chmod 1777 /data/evidence

VOLUME /data/evidence
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
