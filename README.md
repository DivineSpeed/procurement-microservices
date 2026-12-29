# Procurement Microservices

**A procurement system that keeps accepting invoices when one of its services goes down, with a control center that breaks it live to prove it.**

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud-2025.0-6DB33F?logo=spring&logoColor=white)
![Axon](https://img.shields.io/badge/Axon-CQRS_+_event_sourcing-0F766E)
![Resilience4j](https://img.shields.io/badge/Resilience4j-2.2-7C3AED)
![Keycloak](https://img.shields.io/badge/Keycloak-OAuth2_/_OIDC-4D4D4D?logo=keycloak&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Grafana](https://img.shields.io/badge/Prometheus-Grafana_+_Zipkin-F46800?logo=grafana&logoColor=white)

![The control center after running the five types of failure: every scenario recovered](docs/images/failure-scenarios.png)

<p align="center"><em>The control center runs every type of failure, then checks that the system recovered.</em></p>

## Highlights

- **Failures handled by design:** when the product service is down, slow or wrong, the invoice is still accepted as pending, then validated automatically once the service is back.
- **CQRS and event sourcing:** products are stored as events in Axon Server. If the MySQL read model is corrupted, replaying the events rebuilds it.
- **Load balancing and failover:** two instances share the traffic. When one is killed under load, all 40 reads and 8 invoices still succeed.
- **Security at the gateway:** Keycloak login and signed JWTs, with separate permissions for users and administrators.
- **Full observability:** Grafana dashboards and email alerts, plus Zipkin traces that follow one request across four services.
- **341 automated tests** with 93.8% coverage, checked by a Jenkins pipeline and a SonarQube quality gate.

## Architecture

![Architecture: an Angular app calls a gateway secured by Keycloak, which routes to four microservices with their own databases](docs/images/architecture.svg)

| Service | Port | Role |
|---|---|---|
| `gateway-service` | 8090 | single entry point: routing, security, retries |
| `produit-service` | 8091, 8191 | products, stocks and categories, with CQRS |
| `fournisseur-service` | 8092 | suppliers and business sectors |
| `operateur-service` | 8093 | operators |
| `facture-service` | 8094 | invoices and payments; calls the three other services |
| `config-server` | 8888 | central configuration, read from Git and reloaded without a restart |
| `eureka-server` | 8761 | service registry |

Each service owns its database, with its own MySQL user that cannot open the others.

## What happens when something breaks

An invoice needs prices from the product service. These are the failures the control center injects, and how the system reacts:

| Failure | Reaction | Result for the user |
|---|---|---|
| The service crashes | 3 attempts, then a fallback; Docker restarts the service | invoice accepted as pending, validated automatically later |
| The service is too slow | the call is cut after 3 seconds | same |
| The service returns an error | immediate fallback | same |
| The service returns invalid data | the price is checked and rejected | same |
| The service URL is wrong | 3 attempts, then a fallback | same |
| The database is unreachable | fails after 3 seconds instead of hanging, then reconnects by itself | a clear error |

If failures continue, a **circuit breaker** stops calling the failing service, then tests it again before closing. A **rate limiter** also protects the product service from bursts.

## Screenshots

**The circuit breaker opening, testing and closing again during an outage**
![Circuit breaker states in Grafana](docs/images/grafana-circuit-breaker.png)

**One invoice traced across four services**
![Distributed trace of an invoice](docs/images/distributed-trace.png)

**Rebuilding corrupted data by replaying the events**
![Event replay restoring 15 products](docs/images/event-replay.png)

<details>
<summary><b>More: system overview, failover, security</b></summary>

**Live system overview**
![Control center overview](docs/images/control-center.png)

**An instance killed under load, without a single error**
![Failover between two instances](docs/images/failover.png)

**The same request with no token, as a user, as an administrator and with a forged token**
![Gateway security checks](docs/images/gateway-security.png)

</details>

## Run it

Requires Docker with about 8 GB of memory, and JDK 21.

**1. Set the passwords**

```bash
cp .env.example .env                      # replace every "change-me"
cp toolchain/.env.example toolchain/.env  # optional: email alerts
```

**2. Build the images**

```bash
./mvnw clean package -DskipTests
./mvnw -f demo/control/pom.xml clean package -DskipTests

build() {
  docker build -f docker/service.Dockerfile --build-arg MODULE=$1 --build-arg PORT=$2 \
    --build-arg HEALTH_PATH=$3 -t achat/$1:phase-8 $1
}
build config-server 8888 /actuator/health
build eureka-server 8761 /actuator/health
build gateway-service 8090 /actuator/health/liveness
build produit-service 8091 /actuator/health/liveness
build fournisseur-service 8092 /actuator/health/liveness
build operateur-service 8093 /actuator/health/liveness
build facture-service 8094 /actuator/health/liveness

docker build -t achat/frontend:phase-8 frontend
docker build -t achat/demo-control:phase-8 demo/control
docker build -t achat/demo-console:phase-8 demo/console
```

**3. Start everything**

```bash
# monitoring first: it creates the shared Docker network
(cd toolchain && docker compose --profile monitoring up -d prometheus grafana zipkin)

for v in achat-mysql-data achat-toolchain_axonserver_data \
         achat-toolchain_axonserver_events achat-toolchain_axonserver_log; do
  docker volume create $v
done

export CONFIG_PROFILE=native                    # read config-repo/ from this folder
export PRODUIT_SERVICE_PROFILES=chaos-monkey PRODUIT_SERVICE_2_PROFILES=chaos-monkey
docker compose --profile instance2 --profile demo up -d --wait
```

| Interface | Address |
|---|---|
| Web app | http://localhost:4200 (users `achat-admin` and `achat-user`, passwords from `.env`) |
| Control center | http://localhost:4300 |
| Grafana | http://localhost:3000 |
| Zipkin | http://localhost:9411 |
| Eureka | http://localhost:8761 |
| Axon Server | http://localhost:8024 |

`scripts/seed-demo-data.ps1` fills the application with demo data.

## Project structure

```
├── gateway-service/       entry point and security
├── produit-service/       products (CQRS with Axon)
├── fournisseur-service/   suppliers
├── operateur-service/     operators
├── facture-service/       invoices, Feign clients, Resilience4j
├── config-server/         serves the settings in config-repo/
├── eureka-server/         service registry
├── frontend/              Angular web app
├── demo/                  control center: Spring Boot backend and React console
├── toolchain/             Jenkins, SonarQube, Prometheus, Grafana, Zipkin
└── Jenkinsfile            build, tests, quality gate, images
```

## How it was built

The starting point was a single Spring Boot 2.5 / Java 8 application. It was migrated to Spring Boot 3.5 and Java 21, then split into microservices over **10 phases**, each ending in a tagged release. The [issues](../../issues?q=is%3Aissue), [pull requests](../../pulls?q=is%3Apr) and [tags](../../tags) show the whole progression.

The deployment of the original application to Kubernetes is a separate project: [procurement-devops-pipeline](https://github.com/DivineSpeed/procurement-devops-pipeline).
