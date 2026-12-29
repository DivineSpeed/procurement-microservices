# Angular frontend image: build + unit tests in Node, served by unprivileged nginx (non-root, port 8080).
# Versions pinned (each released at least 2 weeks before its pin; updated in #70: node 24.22.3 of 11/11/2026,
# nginx-unprivileged 1.30.6 of 19/10/2026).

# ---- Stage 1: install, test, build -------------------------------------------------------------
FROM node:24.22.3-alpine AS build
WORKDIR /app
ENV NG_CLI_ANALYTICS=false

# Dependencies first: this layer is cached as long as package*.json do not change
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
# Unit tests (Vitest + jsdom) run here, so CI tests the frontend without Node installed in Jenkins
RUN npx ng test --watch=false
RUN npx ng build --configuration production

# ---- Stage 2: serve ---------------------------------------------------------------------------
FROM nginxinc/nginx-unprivileged:1.30.6-alpine

LABEL org.opencontainers.image.title="achat-frontend" \
      org.opencontainers.image.description="Angular frontend of the achat microservices (DS Microservices GL5)" \
      org.opencontainers.image.source="https://github.com/DivineSpeed/procurement-microservices"

# #70: the backend is the API Gateway (the monolith achat-service:8089 is gone since Phase 3).
# Defaults for Docker Compose (../docker-compose.yml): Docker's embedded DNS + the Gateway's container name.
# Another platform overrides both (e.g. Kubernetes: NGINX_RESOLVER=kube-dns.kube-system.svc.cluster.local, the Gateway Service).
ENV NGINX_RESOLVER=127.0.0.11 \
    BACKEND_HOST=gateway-service:8090

COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html

EXPOSE 8080
# nginx-unprivileged runs as user nginx (uid 101); HEALTHCHECK for docker run / compose
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
