import type { Action } from './ActionScreen';

/** The titles are the ones of demo-control's actions */
export const FEIGN: Action[] = [
  {
    id: 'feign-facture',
    title: "Les appels Feign d'une facture",
    description: 'Les prix demandés à produit-service, et la trace',
  },
  {
    id: 'feign-panne',
    title: 'Les mêmes appels, produit-service arrêté',
    description: 'Les essais échoués, visibles dans la trace',
  },
];
