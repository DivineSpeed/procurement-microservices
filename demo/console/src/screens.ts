/** The sidebar: the System overview and the 8 cards, in the order of the demo. The id is the URL hash. */
export interface Screen {
  id: string;
  label: string;
  title: string;
  subtitle: string;
}

export const SCREENS: [Screen, ...Screen[]] = [
  {
    id: 'systeme',
    label: "Vue d'ensemble",
    title: "Vue d'ensemble du système",
    subtitle: 'Les microservices, la Gateway et les bases de données, en direct',
  },
  {
    id: 'pannes',
    label: '1. Défaillances',
    title: 'Les 5 types de défaillances',
    subtitle: 'Service arrêté, latence, réponse incorrecte, mauvaise URL, base inaccessible',
  },
  {
    id: 'resilience',
    label: '2. Resilience4j',
    title: 'Resilience4j',
    subtitle: 'Retry, Circuit Breaker, Rate Limiter',
  },
  {
    id: 'charge',
    label: '3. Équilibrage de charge',
    title: 'Équilibrage de charge',
    subtitle: 'Deux instances de produit-service, puis une instance qui tombe',
  },
  {
    id: 'feign',
    label: '4. Feign et Zipkin',
    title: 'Communication entre microservices',
    subtitle: 'Les appels OpenFeign d’une facture, et leur trace dans Zipkin',
  },
  {
    id: 'cqrs',
    label: '5. CQRS et Axon',
    title: 'CQRS avec Axon',
    subtitle: 'Commande, événement, projection, requête',
  },
  {
    id: 'securite',
    label: '6. Sécurité',
    title: 'Sécurité de la Gateway',
    subtitle: 'La même requête sans jeton, en utilisateur, en administrateur',
  },
  {
    id: 'config',
    label: '7. Config Server',
    title: 'Configuration centralisée',
    subtitle: 'Une valeur modifiée dans Git, rechargée sans redémarrage',
  },
  {
    id: 'surveillance',
    label: '8. Surveillance',
    title: 'Surveillance',
    subtitle: 'Prometheus, Grafana, Eureka',
  },
];
