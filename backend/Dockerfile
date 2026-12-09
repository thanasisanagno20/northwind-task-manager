# syntax=docker/dockerfile:1
# Backend image: build with Maven, run the layered Spring Boot app as a non-root user on a JRE-only base.

FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /src
# Dependencies first, so code changes reuse the cached dependency layer.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
# Tests need Docker (Testcontainers) and run in CI and with ./mvnw verify, not inside the image build.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && cp target/task-manager-backend-*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21.0.13.1_2-jre-alpine
RUN addgroup -S app && adduser -S -G app -H app
WORKDIR /app
# Least-changing layers first: dependencies, loader, snapshots, then the application classes.
COPY --from=build /src/extracted/dependencies/ ./
COPY --from=build /src/extracted/spring-boot-loader/ ./
COPY --from=build /src/extracted/snapshot-dependencies/ ./
COPY --from=build /src/extracted/application/ ./
USER app
EXPOSE 8081
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
