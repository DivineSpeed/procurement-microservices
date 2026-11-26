# Runtime image for the achat Spring Boot app (Spring Boot 3.5 / Java 21).
# The jar is built beforehand by Maven (`mvnw package` from the repo root, or the Jenkins build stage).
# Build context = this folder (achat-service/): docker build -t achat:boot3 achat-service
# Pinned to the same Java 21 update the project builds with (21.0.13).
FROM eclipse-temurin:21.0.13_9-jre-alpine-3.24

LABEL org.opencontainers.image.title="achat" \
      org.opencontainers.image.description="Spring Boot achat API (DS Microservices GL5)" \
      org.opencontainers.image.source="https://github.com/DivineSpeed/achat-microservices"

# Non-root user with a numeric UID, so Kubernetes can verify runAsNonRoot
RUN addgroup -S -g 10001 achat && adduser -S -u 10001 -G achat achat

WORKDIR /app
COPY --chown=10001:10001 target/achat.jar app.jar

# Read automatically by the JVM (overridable at runtime, e.g. in Kubernetes next to the memory limit):
#  - explicit heap/metaspace: predictable memory per service on a laptop running many of them
#    (Java 21 is container-aware, but the default heap is only 1/4 of the limit); 512m heap + 192m
#    metaspace + threads fit a 768Mi container limit
#  - exit on OutOfMemoryError so the orchestrator restarts the container instead of keeping a broken JVM
ENV JAVA_TOOL_OPTIONS="-Xms256m -Xmx512m -XX:MaxMetaspaceSize=192m -XX:+ExitOnOutOfMemoryError"

USER 10001
EXPOSE 8089

# For `docker run` / compose; Kubernetes uses its own probes on the same endpoint
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8089/SpringMVC/actuator/health/liveness || exit 1

# Exec form: java is PID 1 and receives SIGTERM directly (graceful stop)
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
