import type { Action } from './ActionScreen';

/** The titles are the ones of demo-control's actions */
export const RESILIENCE: Action[] = [
  {
    id: 'resilience-retry',
    title: "Retry : un nouvel essai sauve l'appel",
    description: 'Une instance tombe, l’utilisateur ne remarque rien',
  },
  {
    id: 'resilience-circuit',
    title: 'Circuit Breaker : couper les appels inutiles',
    description: 'Fermé, ouvert, semi-ouvert, puis refermé',
  },
  {
    id: 'resilience-limite',
    title: 'Rate Limiter : 5 requêtes par seconde',
    description: '10 requêtes en même temps sur une instance',
  },
];
