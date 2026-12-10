import { HttpErrorResponse, HttpHandlerFn, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { Injectable, computed, inject } from '@angular/core';
import { KEYCLOAK_EVENT_SIGNAL } from 'keycloak-angular';
import Keycloak from 'keycloak-js';
import { catchError, throwError } from 'rxjs';

/**
 * #71: the realm and client of Keycloak (docker/keycloak/achat-realm.json). Same URL in both run modes: the browser
 * always reaches Keycloak on the host's port 8180, and the tokens' issuer is that URL (the Gateway checks it).
 */
export const KEYCLOAK_CONFIG = {
  url: 'http://localhost:8180',
  realm: 'achat',
  clientId: 'achat-front',
} as const;

/** The realm roles the Gateway's rules use (SecurityConfig) */
export type AppRole = 'admin' | 'user';

/**
 * The logged-in user, as the front needs it. Read from the Keycloak instance and recomputed at each Keycloak event
 * (login, token refresh, logout), so templates can use the signals directly.
 * <ul>
 *   <li>admin: every action;</li>
 *   <li>user: reading everything, creating factures and reglements (the Gateway refuses the rest with 403).</li>
 * </ul>
 * Hiding a button is comfort only: the Gateway is what enforces the rules.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly keycloak = inject(Keycloak);
  private readonly events = inject(KEYCLOAK_EVENT_SIGNAL);

  /** preferred_username of the token (achat-admin, achat-user) */
  readonly username = computed(() => {
    this.events();
    return (this.keycloak.tokenParsed?.['preferred_username'] as string | undefined) ?? '';
  });

  /** First and last name when Keycloak has them, else the username */
  readonly displayName = computed(() => {
    this.events();
    const t = this.keycloak.tokenParsed;
    const name = [t?.['given_name'], t?.['family_name']].filter(Boolean).join(' ');
    return name || this.username();
  });

  readonly isAdmin = computed(() => {
    this.events();
    return this.keycloak.hasRealmRole('admin');
  });

  readonly isUser = computed(() => {
    this.events();
    return this.keycloak.hasRealmRole('user');
  });

  /** Creating a facture or a reglement: the daily work of both roles */
  readonly canCreateFacturesAndReglements = computed(() => this.isAdmin() || this.isUser());

  /** Label of the role chip in the toolbar */
  readonly roleLabel = computed(() => (this.isAdmin() ? 'admin' : this.isUser() ? 'user' : 'aucun rôle'));

  logout(): void {
    void this.keycloak.logout({ redirectUri: window.location.origin });
  }

  login(): void {
    void this.keycloak.login({ redirectUri: window.location.href });
  }
}

/**
 * A 401 from the Gateway means the token was refused (session ended in Keycloak, or expired without a refresh):
 * back to Keycloak's login page, then to the same page. A 403 is left to the page (Notifier explains it).
 */
export const sessionExpiredInterceptor: HttpInterceptorFn = (req: HttpRequest<unknown>, next: HttpHandlerFn) => {
  const keycloak = inject(Keycloak);
  return next(req).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401 && req.url.startsWith('/SpringMVC/')) {
        void keycloak.login({ redirectUri: window.location.href });
      }
      return throwError(() => err);
    }),
  );
};
