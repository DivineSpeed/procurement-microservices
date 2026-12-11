# demo-console image (#87): the React console, built in Node, served by unprivileged nginx (same images as ../../frontend)
FROM node:24.22.3-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.30.6-alpine
LABEL org.opencontainers.image.title="demo-console" \
      org.opencontainers.image.description="Demo control center, React console (achat microservices, DS Microservices GL5)"
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s --start-interval=2s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
