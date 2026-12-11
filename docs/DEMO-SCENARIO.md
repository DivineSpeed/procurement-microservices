# Demo guide

Two parts:
1. **The business story** (~6 min), in the Angular front: what the application does.
2. **The control center** (~15 min), http://localhost:4300: how the architecture works, and what happens when it breaks.

Instructions are in English; the sentences to say in front of the teacher are in French.

## Before the demo (not in front of the teacher)

| | When | Command / action | Expected |
|---|---|---|---|
| 1 | 1 h before | Docker Desktop started, `docker ps` empty (Jenkins and SonarQube stopped: the memory is needed) | empty list |
| 2 | 1 h before | `start-stack.ps1 -Demo` | `DEMO CONSOLE : http://localhost:4300` after about 5 min. Let it finish: green in Docker Desktop means "running", not "ready" |
| 3 | 45 min before | `reset-demo-data.ps1` (asks YES), **then `start-stack.ps1 -Demo` again** | clean data. The reset restarts produit-service without Chaos Monkey: the second start puts it back |
| 4 | 30 min before | Control center: run **Défaillances > Tout lancer** once | 6 green lines, 5 to 6 min |
| 5 | 15 min before | Open the tabs: control center, front as **achat-admin** (normal window) and **achat-user** (private window), Grafana (logged in), GitHub (logged in), Postman | all ready |

Passwords: in `.env`. Never on screen. Nothing is rebuilt or edited on the day.

# Part 1: the business story

A ~6 minute story in the Angular front, from login to the dashboard. Every request goes browser → front (nginx) → API
Gateway (JWT checked) → microservice. Fallback: the same story through the API, `scripts\demo-scenario.ps1`.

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
    invoice would be accepted **En attente** and completed by a job (shown in part 2).
- **Fallback:** `demo-scenario.ps1`, step 3.

### 4. Payment and dashboard (private window, achat-user), ~1 min
- **Do:**
  - **Règlements** → *Nouveau règlement* for half of that invoice.
  - Then **Tableau de bord**: the counters, the stocks below their minimum, the chiffre d'affaire and the recovery rate
    for the period.
- **Say:** reglements live in facture-service's own database. Each microservice owns its database (four MySQL
  databases, one user each).
- **Fallback:** `demo-scenario.ps1`, step 4.

## What the story demonstrates (brief)
| Brief | Where in the story |
|---|---|
| API Gateway: routing and security | every call: one entry point, JWT + roles (step 1) |
| Config Server, Eureka | the services' configuration from Git; the chips = Eureka registrations |
| Autonomous microservices, one database each | 4 services, 4 databases (step 4) |
| Synchronous communication, OpenFeign | the invoice priced by facture-service (step 3) |
| Load balancing | `produit ×2`: the Feign and Gateway calls are spread over both instances |
| CQRS with Axon | the produit's commands, events and read model (step 2) |
| Resilience4j, failures | protecting step 3; shown in part 2 |
| Micrometer, Prometheus, Grafana, Zipkin | part 2 |

# Part 2: the control center

Open http://localhost:4300. Follow the sidebar from top to bottom. One demo at a time: talk while it finishes.

| Screen | Run | Time | Say |
|---|---|---|---|
| **Vue d'ensemble** | nothing | 1 min | « Quatre microservices, une Gateway, une base par service. Chaque utilisateur MySQL est refusé sur les trois autres bases. » |
| **1. Défaillances** | scenario 1 | 1 to 1½ min | « produit-service tombe. La facture est quand même acceptée, en attente. Docker redémarre le service, et la tâche automatique valide la facture. Personne n'est intervenu. » |
| | scenarios 2, 3a, 3b | 5 to 30 s each | « Même réaction, pour une autre raison : lent, en erreur, ou une réponse fausse. » |
| | scenario 4 | 2½ min | « Une mauvaise version est déployée, puis on revient en arrière. » Talk about Eureka while it deploys |
| | scenario 5 | 35 s | « Sans base, l'erreur arrive en 3 secondes au lieu de bloquer, et tout se reconnecte seul. » |
| **2. Resilience4j** | Circuit Breaker | 25 s | « À gauche, les réglages, lus dans Git. À droite, le circuit fait exactement ce qu'ils disent. » |
| | Retry, Rate Limiter | 30 s, 3 s | « Le nouvel essai tombe sur l'autre instance : l'utilisateur n'a rien vu. » |
| **3. Équilibrage** | both | 10 s, 90 s | « Une instance meurt en pleine activité : 40 lectures, aucune erreur. » |
| **4. Feign et Zipkin** | the first one | 5 s | « Une seule requête, quatre services, un seul identifiant de trace. » |
| **5. CQRS et Axon** | both | 4 s, 1 min | « MySQL garde l'état actuel, Axon garde l'historique. Je détruis MySQL, et je le reconstruis à partir des événements. » |
| **6. Sécurité** | the demo, then the 3 steps below | 2 min | « La même requête, trois identités, trois réponses. » |
| **7. Config Server** | edit on GitHub, then *Recharger* | 1-2 min | « Je change une valeur dans Git. Les services la prennent sans redémarrer. » |
| **8. Surveillance** | open the *Resilience4j* dashboard | 1 min | « Toutes les pannes de tout à l'heure sont là. » |

**Short of time (5 min):** scenario 1, Circuit Breaker, the Feign trace, the CQRS replay, security.

## Security, outside the control center
The console shows its own requests; these three steps let the teacher see the Gateway's answers directly.
1. **Browser:** http://localhost:8090/SpringMVC/produit/retrieve-all-produits in a new tab → 401.
2. **Angular:** the private window (achat-user) has no delete button, the normal one (achat-admin) has.
3. **Postman:** a DELETE with achat-user's token → 403. « Le bouton n'est pas seulement caché : la Gateway refuse. »

## Config Server, step by step
1. *Modifier sur GitHub*; change only the text after `message:`; commit directly to `development`.
2. Wait up to 30 s: box 2 shows the new value, box 3 turns yellow.
3. *Recharger*.

## Likely questions

| Question | Answer |
|---|---|
| Pourquoi le circuit reste fermé après 3 échecs ? | « Il faut au moins 5 appels pour décider, et 50 % d'échecs. Une facture n'en fait que 3. » If the strip shows OPEN later in scenario 1: « La tâche automatique a réessayé pendant la panne : le 5e échec a ouvert le circuit. » |
| Pourquoi ne pas réessayer une lenteur ou une erreur 500 ? | « Insister surchargerait un service déjà en difficulté. On ne réessaie que les problèmes passagers du réseau. » |
| Pourquoi 202 et pas 200 ? | « La facture est acceptée, mais pas encore terminée. C'est le sens du code 202. » |
| Différence entre 401 et 403 ? | « 401 : je ne sais pas qui vous êtes. 403 : je sais qui vous êtes, mais vous n'avez pas le droit. » |
| Pourquoi le port 8091 répond sans jeton ? | « La sécurité est à la Gateway, le seul point d'entrée. Ces ports ne sont ouverts que sur mon PC, pour Swagger et les tests. » |
| Pourquoi 6 et 4, et pas 5 et 5 ? | « Chaque instance à son tour, mais la liste des instances est rafraîchie toutes les 5 secondes. » |
| Pourquoi arrêter une instance pour le rejeu ? | « Les deux se partagent la projection. Pour rejouer, une seule doit tout contrôler. » |
| À quoi sert Axon si on a MySQL ? | « MySQL dit où on en est. Axon dit comment on y est arrivé, et permet de tout reconstruire. » |
| Pourquoi Spring Cloud LoadBalancer et pas Ribbon ? | « Ribbon n'est plus compatible avec Spring Boot 3. » |

## If something goes wrong

| Problem | Do |
|---|---|
| A demo ends in red | **Retour à la normale** (1 to 1½ min), then run it again. It usually names what was not ready |
| The console does not answer | `docker restart demo-control`, then Ctrl+F5 |
| "Chaos Monkey n'est pas chargé" | `start-stack.ps1 -Demo` again |
| The trace does not appear | Zipkin is not running: `start-stack.ps1 -Demo` again |
| No internet | start with `start-stack.ps1 -Demo -ConfigBackend native` (the configuration is read from the PC), and skip the GitHub step of the Config Server |
| The console cannot be used at all | the scripts: `failure-scenarios.ps1`, `lb-check.ps1`, `failover-check.ps1`, `tracing-check.ps1`, `cqrs-check.ps1`, `security-check.ps1` |

After the demo: `stop-stack.ps1` (it also stops the control center and the monitoring), before quitting Docker Desktop.
