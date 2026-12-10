# Custom Jenkins controller for the achat microservices CI (#79).
# Jenkins runs on its own JDK 21, which also builds the project (Java 21, Maven through the repo's ./mvnw). The docker
# CLI + buildx plugin talk to the host's daemon through the mounted socket (image builds, Sonar scanner container).
# Versions pinned for reproducibility; each one released at least 2 weeks before 10/12/2026.
#
# #79: no CD in this project any more (Phase 10 not required) and no Java 8 code left: JDK 8, Maven 3.9 (the pipeline
# uses ./mvnw), Terraform, AWS CLI and kubectl removed (~600 MB). Plugins pinned with all their dependencies.

ARG JENKINS_VERSION=2.580.3
ARG DOCKER_CLI_TAG=29.9.3-cli

FROM docker:${DOCKER_CLI_TAG} AS dockercli

FROM jenkins/jenkins:${JENKINS_VERSION}-lts-jdk21

USER root

# Docker CLI + buildx/compose plugins (static binaries); the daemon is the host's, via the socket
COPY --from=dockercli /usr/local/bin/docker /usr/local/bin/docker
COPY --from=dockercli /usr/local/libexec/docker/cli-plugins /usr/local/libexec/docker/cli-plugins

USER jenkins

# Plugins preinstalled at build time (the setup wizard still runs, for the admin account: choose "None" there).
# plugins.txt lists every plugin with its exact version, dependencies included; --latest false keeps
# jenkins-plugin-cli from upgrading a dependency to a newer release than the pinned one.
COPY --chown=jenkins:jenkins plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --latest false --plugin-file /usr/share/jenkins/ref/plugins.txt
