# Demo scenario: one business story through the API Gateway

A ~6 minute story in the Angular front, from login to the dashboard. Every request goes browser → front (nginx) → API
Gateway (JWT checked) → microservice.

The same story runs through the API with `scripts\demo-scenario.ps1` (outside the repo): use it as the fallback if the
browser misbehaves, or as a quick rehearsal. The failure demos (service down, latency, wrong answer, wrong URL,
database down) are not part of this story; they are shown separately with `failure-scenarios.ps1`.

## Before the demo (5 min, not in front of the jury)

| | Command / action | Expected |
|---|---|---|
| 1 | `start-stack.ps1 -Mode docker`, then `start-stack.ps1 -Only produit-service -Instance 2` | all containers healthy |
| 2 | `docker compose -f toolchain\docker-compose.yml --profile monitoring up -d prometheus grafana zipkin` | optional (Grafana, Zipkin) |
| 3 | `reset-demo-data.ps1` (asks YES) | clean data: 9 produits, 4 fournisseurs, 6 factures... |
| 4 | Two browser windows on http://localhost:4200: a normal one and a **private** one | two separate Keycloak sessions |
| 5 | Normal window: log in as **achat-admin**; private window: as **achat-user** | toolbar shows the name and the role |

Passwords: `ACHAT_ADMIN_PASSWORD` / `ACHAT_USER_PASSWORD` in `.env`. Never on screen.

## The story

### 1. The user's view (private window, achat-user), ~1 min
- **Show:** the toolbar.
  - The green chips: the Gateway, and one chip per microservice (`produit ×2`: two instances registered in Eureka).
  - The name and the **user** role, read from the Keycloak token.
  - Open **Produits** and **Factures**: the data is there, with no edit or delete buttons.
- **Say:**
  - The front logged in with Keycloak (OpenID Connect, Authorization Code + PKCE) and sends the access token on each
    API call.
  - The Gateway checks the token (signature, issuer, audience, expiry) and the role.
  - A user may read everything and create invoices and payments. Anything else is refused by the Gateway (403), not
    only hidden by the front.
- **Fallback:** `demo-scenario.ps1`, step 1. It shows the 403 of a DELETE with the user's token.

### 2. The admin's work (normal window, achat-admin), ~2 min
- **Do:**
  - **Fournisseurs** → *Nouveau fournisseur*: code `F-DEMO`, libellé `Fournisseur démo`, catégorie Conventionné.
  - **Produits** → *Nouveau produit*: code `P-DEMO`, libellé `Casque audio`, prix 120.
  - Then on its row: *Affecter à un stock* (Dépôt central Tunis) and *Affecter à une catégorie* (Informatique). The
    Stock and Catégorie columns fill in.
- **Say:**
  - produit-service is CQRS with Axon: each action is a command on the produit aggregate, stored as an event in Axon
    Server, then projected into the read model in MySQL.
  - The answer waits for the projection (read-your-writes), so the list is already up to date.
  - Optional: Axon Server's UI (http://localhost:8024, *Search*) shows the produit's 3 events.
- **Fallback:** `demo-scenario.ps1`, step 2. It prints the produit's events read from Axon Server.

### 3. The user's invoice (private window, achat-user), ~2 min
- **Do:** **Factures** → *Nouvelle facture*:
  - fournisseur `F-DEMO`;
  - line 1 `P-DEMO` × 3 with 10 % discount, line 2 `P-1003 Clavier mécanique` × 1;
  - the estimated total appears; *Créer la facture*.
  - Result: "Facture #n validée : … DT", status **Validée**. Open it (eye icon): the two priced lines.
- **Say:**
  - The amount is not typed: facture-service asks fournisseur-service whether the fournisseur exists, and asks
    produit-service each produit's price. Synchronous calls through OpenFeign, with the instance chosen by Spring Cloud
    LoadBalancer from Eureka.
  - The calls are protected by Resilience4j: timeouts, retry, circuit breaker. If produit-service were down, the
    invoice would be accepted **En attente** and completed by a job (shown in the failure demos).
- **Fallback:** `demo-scenario.ps1`, step 3.

### 4. Payment and dashboard (private window, achat-user), ~1 min
- **Do:**
  - **Règlements** → *Nouveau règlement* for half of that invoice.
  - Then **Tableau de bord**: the counters, the stocks below their minimum, the chiffre d'affaire and the recovery rate
    for the period.
- **Say:** reglements live in facture-service's own database. Each microservice owns its database (four MySQL
  databases, one user each).
- **Fallback:** `demo-scenario.ps1`, step 4.

### Optional closing (if time): the invoice's trace
Zipkin (http://localhost:9411, service *facture-service*, the last *POST*) shows one trace:
- Gateway → facture-service → fournisseur-service and produit-service (Feign), with each hop's duration;
- the same trace id is in the services' logs.

Grafana (http://localhost:3000, folder *achat*) shows the requests per service and the circuit breakers.

## What the story demonstrates (brief)
| Brief | Where in the story |
|---|---|
| API Gateway: routing and security | every call: one entry point, JWT + roles (step 1) |
| Config Server, Eureka | the services' configuration from Git; the chips = Eureka registrations |
| Autonomous microservices, one database each | 4 services, 4 databases (step 4) |
| Synchronous communication, OpenFeign | the invoice priced by facture-service (step 3) |
| Load balancing | `produit ×2`: the Feign and Gateway calls are spread over both instances |
| CQRS with Axon | the produit's commands, events and read model (step 2) |
| Resilience4j, failures | protecting step 3; shown separately with failure-scenarios.ps1 |
| Micrometer, Prometheus, Grafana, Zipkin | optional closing |
