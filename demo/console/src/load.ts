import type { Action } from './ActionScreen';

/** The titles are the ones of demo-control's actions */
export const LOAD: Action[] = [
  {
    id: 'charge-repartition',
    title: 'Répartition entre deux instances',
    description: 'Par la Gateway, puis par Feign',
  },
  {
    id: 'charge-panne',
    title: 'Une instance tombe en pleine activité',
    description: 'Les requêtes continuent, sans erreur',
  },
];
