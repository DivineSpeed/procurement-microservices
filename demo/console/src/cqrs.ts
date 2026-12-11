import type { Action } from './ActionScreen';

/** The titles are the ones of demo-control's actions */
export const CQRS: Action[] = [
  {
    id: 'cqrs-commande',
    title: "Le trajet d'une commande",
    description: 'Commande, événement, projection, requête',
  },
  {
    id: 'cqrs-rejeu',
    title: 'Reconstruire les données grâce aux événements',
    description: 'MySQL abîmé, puis réparé par Axon',
  },
];
