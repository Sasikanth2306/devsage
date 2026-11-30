FROM maven:3.9-eclipse-temurin-21 AS build
# Keep the build small enough for Docker Desktop with ~4 GB of memory.
ENV MAVEN_OPTS="-Xmx512m -XX:+UseSerialGC"
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 devsage && mkdir -p /data/uploads && chown devsage /data/uploads
USER devsage
WORKDIR /app
COPY --from=build /src/target/devsage-backend-*.jar app.jar
ENV STORAGE_PATH=/data/uploads
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
