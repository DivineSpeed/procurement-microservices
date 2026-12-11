import type { Action } from './ActionScreen';

/** The title is the one of demo-control's action */
export const SECURITY: Action[] = [
  {
    id: 'securite-acces',
    title: 'Qui a le droit de faire quoi ?',
    description: 'Sans jeton, utilisateur, administrateur, faux jeton',
  },
];
