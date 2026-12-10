import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

/** Snackbar feedback for every API call. */
@Injectable({ providedIn: 'root' })
export class Notifier {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 3000 });
  }

  error(action: string, err: unknown): void {
    this.snackBar.open(`${action} : ${describeError(err)}`, 'Fermer', { duration: 8000 });
  }
}

/**
 * Human-readable reason for a failed HTTP call. The services and the Gateway answer RFC 7807 problem bodies: their
 * "detail" is added when present (e.g. "fournisseurId is required").
 */
export function describeError(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const detail = problemDetail(err);
    if (err.status === 0) {
      return 'API injoignable';
    }
    if (err.status === 401) {
      return 'session expirée : reconnexion (401)';
    }
    if (err.status === 403) {
      return 'action réservée à un administrateur (403)';
    }
    if (err.status === 404) {
      return detail ? `introuvable (404) : ${detail}` : 'élément introuvable (404)';
    }
    if (err.status === 400) {
      return detail ? `requête invalide (400) : ${detail}` : 'requête invalide (400)';
    }
    if (err.status === 429) {
      return 'trop de requêtes, réessayez dans une seconde (429)';
    }
    if (err.status >= 500) {
      return `erreur serveur (${err.status}) : l'élément est peut-être encore utilisé ailleurs`;
    }
    return `${err.status} ${err.statusText}`;
  }
  return 'erreur inattendue';
}

/** The "detail" of an RFC 7807 problem body, if the error has one */
function problemDetail(err: HttpErrorResponse): string | undefined {
  const body = err.error as { detail?: unknown } | null;
  return body && typeof body === 'object' && typeof body.detail === 'string' ? body.detail : undefined;
}
