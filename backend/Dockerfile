# syntax=docker/dockerfile:1
# (First line: selects the Dockerfile syntax version, which enables features such as --mount below.)
# Backend image: build with Maven, run the layered Spring Boot app as a non-root user on a JRE-only base.
# Two stages ("multi-stage build"): the first stage has the heavy build tools, the second contains only what
# is needed to run, so the final image is small and has fewer things that can be attacked.

# ---- Stage 1: build ----
# Maven + a full JDK 21 (the compiler). "AS build" names the stage so the next stage can copy from it.
FROM maven:3.9.16-eclipse-temurin-21 AS build
# All following commands run in /src.
WORKDIR /src
# Dependencies first, so code changes reuse the cached dependency layer.
# (Docker caches each instruction's result; pom.xml changes rarely, so this expensive step is usually skipped.)
COPY pom.xml .
# Download all dependencies. The cache mount keeps Maven's repository between builds, which makes rebuilds fast.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
# Now copy the source code (changes often, so it comes after the dependency step).
COPY src ./src
# Tests need Docker (Testcontainers) and run in CI and with ./mvnw verify, not inside the image build.
# Build the jar without tests, copy it to a fixed name, then split it into layers (dependencies, loader,
# snapshot dependencies, our own classes) so Docker only re-uploads the layer that changed.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && cp target/task-manager-backend-*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---- Stage 2: run ----
# Only a JRE (no compiler, no Maven) on a tiny Alpine Linux base.
FROM eclipse-temurin:21.0.13.1_2-jre-alpine
# Take the security fixes of the Alpine packages that are newer than the base image (runs while still root).
RUN apk upgrade --no-cache
# A system user and group without a login or home directory: the application must not run as root.
RUN addgroup -S app && adduser -S -G app -H app
WORKDIR /app
# Least-changing layers first: dependencies, loader, snapshots, then the application classes.
COPY --from=build /src/extracted/dependencies/ ./
COPY --from=build /src/extracted/spring-boot-loader/ ./
COPY --from=build /src/extracted/snapshot-dependencies/ ./
COPY --from=build /src/extracted/application/ ./
# From here on (and when the container runs) use the unprivileged user.
USER app
# Documentation only: the application listens on port 8081 (docker-compose publishes it).
EXPOSE 8081
# Use at most 75% of the container's memory for the Java heap, and stop the process if memory runs out
# (so Docker restarts it) instead of leaving a half-broken application running.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
# Start the application with Spring Boot's launcher. The list form runs java directly (no shell), so it
# receives stop signals and shuts down cleanly.
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
