import type { Action } from './ActionScreen';

/** The titles are the ones of demo-control's actions: they link the results to the lines. */
export const FAILURES: Action[] = [
  {
    id: 'pannes-toutes',
    title: 'Les 5 types de défaillances',
    description: 'Toutes les pannes, l’une après l’autre',
    button: 'Tout lancer',
  },
  {
    id: 'panne-arret',
    title: "1. Disponibilité : un service s'arrête",
    description: 'produit-service tombe, Docker le redémarre',
  },
  {
    id: 'panne-latence',
    title: '2. Temps de réponse : latence de plus de 5 s',
    description: 'produit-service devient très lent',
  },
  {
    id: 'panne-erreur',
    title: '3a. Réponse en erreur : HTTP 500',
    description: 'produit-service répond par une erreur',
  },
  {
    id: 'panne-incorrecte',
    title: '3b. Réponse incorrecte : données corrompues',
    description: 'produit-service renvoie un produit sans prix',
  },
  {
    id: 'panne-url',
    title: '4. Erreur réseau : URL mal configurée',
    description: 'facture-service est déployé avec une mauvaise URL',
  },
  {
    id: 'panne-base',
    title: '5. Dépendance externe : base de données inaccessible',
    description: 'MySQL est arrêté',
  },
];
