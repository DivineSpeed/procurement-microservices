import { Facture } from '../../core/models';

export interface StatutBadge {
  label: string;
  /** CSS class next to "badge" (styles.scss): ok, pending, warn */
  css: 'ok' | 'pending' | 'warn';
}

/**
 * #71: how an invoice's state is shown. Cancelled (archivee) wins; then facture-service's statut. An invoice stored
 * before the Phase 4 fallback has no statut: it was validated.
 */
export function statutBadge(f: Facture): StatutBadge {
  if (f.archivee) {
    return { label: 'Annulée', css: 'warn' };
  }
  switch (f.statut) {
    case 'EN_ATTENTE':
      return { label: 'En attente', css: 'pending' };
    case 'REJETEE':
      return { label: 'Rejetée', css: 'warn' };
    default:
      return { label: 'Validée', css: 'ok' };
  }
}
