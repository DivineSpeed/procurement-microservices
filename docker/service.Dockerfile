# syntax=docker/dockerfile:1
# One image recipe for the 7 Spring Boot services (#69). The jar is built beforehand on the host by Maven
# (`mvnw clean verify`: tests already run; the same jar Jenkins builds in Phase 9). Build context = the module folder:
#   docker build -f docker/service.Dockerfile --build-arg MODULE=produit-service --build-arg PORT=8091 \
#                -t achat/produit-service:phase-8 produit-service
# Only target/<module>.jar enters the build context (docker/service.Dockerfile.dockerignore).
#
# Build arguments:
#   MODULE       Maven module = jar name (target/<MODULE>.jar)                     required
#   PORT         the service's port (EXPOSE + health check)                         required
#   HEALTH_PATH  health check path; config-server and eureka-server use /actuator/health (they do not read
#                config-repo, where the liveness/readiness probes are enabled for the other services)
#
# Base image: Temurin 21 JRE on Alpine, latest patch released at least 2 weeks ago (21.0.13.1_2, 20/11/2026).
ARG JAVA_IMAGE=eclipse-temurin:21.0.13.1_2-jre-alpine-3.24

# ---- Stage 1: split the fat jar into layers ----------------------------------------------------------------
# Spring Boot's "tools" jar mode (spring-boot-jarmode-tools, inside every jar) extracts the layers listed in
# BOOT-INF/layers.idx: dependencies, spring-boot-loader, snapshot-dependencies, application. app.jar is then a
# thin jar whose manifest class path points at lib/. Each layer becomes its own image layer below: a code change
# rebuilds only the small "application" layer, the 45-110 MB of dependencies stay cached.
FROM ${JAVA_IMAGE} AS extract
ARG MODULE
WORKDIR /extract
COPY target/${MODULE}.jar fat.jar
RUN java -Djarmode=tools -jar fat.jar extract --layers --destination layers --application-filename app.jar

# ---- Stage 2: runtime -------------------------------------------------------------------------------------------
FROM ${JAVA_IMAGE}
ARG MODULE
ARG PORT
ARG HEALTH_PATH=/actuator/health/liveness

LABEL org.opencontainers.image.title="${MODULE}" \
      org.opencontainers.image.description="achat microservices (DS Microservices GL5): ${MODULE}" \
      org.opencontainers.image.source="https://github.com/DivineSpeed/achat-microservices"

# Non-root user with a numeric UID (Kubernetes can verify runAsNonRoot). The application files stay owned by
# root: the service can read them, not change them.
RUN addgroup -S -g 10001 achat && adduser -S -u 10001 -G achat achat

WORKDIR /app
# Least changing first (layer cache)
COPY --from=extract /extract/layers/dependencies/ ./
COPY --from=extract /extract/layers/spring-boot-loader/ ./
COPY --from=extract /extract/layers/snapshot-dependencies/ ./
COPY --from=extract /extract/layers/application/ ./

# Read by the JVM at startup (overridable per container, e.g. in docker-compose.yml):
#  - heap = 50 % of the container's memory limit (Java 21 is container-aware; the default is only 25 %). The
#    container MUST run with a memory limit (mem_limit in the compose file), or half of the whole Docker VM is
#    allowed. The other half is needed: measured in #70, these services use 150-210 MiB outside the heap (metaspace
#    100-140 MiB, code cache 30-50 MiB, compressed classes, gRPC direct buffers 33 MiB, ~60 thread stacks). With
#    70 % (first value, #69) a 512 MiB container had ~150 MiB left: a heap growing under load would push it over its
#    limit and the kernel would kill it (exit 137). 50 % of 512 MiB = 256 MiB, the -Xmx of the jar mode since Phase 2.
#  - exit on OutOfMemoryError, so Docker restarts the container instead of keeping a broken JVM;
#  - the business time zone (dates of invoices and produits), as the JVMs of the jar mode run on the PC's zone.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:+ExitOnOutOfMemoryError -Duser.timezone=Africa/Tunis" \
    HEALTH_PORT=${PORT} \
    HEALTH_PATH=${HEALTH_PATH}

USER 10001
EXPOSE ${PORT}

# For docker compose (depends_on: condition: service_healthy); Kubernetes uses its own probes. Liveness, not
# /actuator/health: a business service whose shared MySQL is down is alive (it answers 500 / fallbacks, #38).
# SERVER_PORT, when set (2nd produit-service instance, 8191), wins over the port baked in at build time.
# --start-interval: checked every 3 s while starting, so the next service in the start order goes as soon as possible.
HEALTHCHECK --interval=15s --timeout=3s --start-period=180s --start-interval=3s --retries=3 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${SERVER_PORT:-${HEALTH_PORT}}${HEALTH_PATH}" || exit 1

# Exec form: java is PID 1 and gets SIGTERM directly (graceful shutdown on docker stop)
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
