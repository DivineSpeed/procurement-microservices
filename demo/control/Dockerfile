# syntax=docker/dockerfile:1
# demo-control image (#87), from the jar built and tested by .\mvnw -f demo\control\pom.xml clean verify.
# The docker CLI talks to the host's daemon through the socket mounted by docker-compose.yml (same CLI version as the
# Jenkins image).
FROM docker:29.9.3-cli AS dockercli

FROM eclipse-temurin:21.0.13.1_2-jre-alpine-3.24
LABEL org.opencontainers.image.title="demo-control" \
      org.opencontainers.image.description="Demo control center, backend (achat microservices, DS Microservices GL5)"
COPY --from=dockercli /usr/local/bin/docker /usr/local/bin/docker
RUN addgroup -S -g 10001 achat && adduser -S -u 10001 -G achat achat
WORKDIR /app
COPY target/demo-control.jar app.jar
# 40 % of the 320 MB limit = 128 MB of heap (a small web app)
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=40 -XX:+ExitOnOutOfMemoryError -Duser.timezone=Africa/Tunis"
USER 10001
EXPOSE 8095
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --start-interval=2s --retries=3 \
  CMD wget -q -O /dev/null http://127.0.0.1:8095/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
