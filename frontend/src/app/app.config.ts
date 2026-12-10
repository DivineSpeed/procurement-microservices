import { ApplicationConfig, LOCALE_ID, provideBrowserGlobalErrorListeners } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { TitleStrategy, provideRouter, withComponentInputBinding } from '@angular/router';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import {
  AutoRefreshTokenService,
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
  IncludeBearerTokenCondition,
  UserActivityService,
  createInterceptorCondition,
  includeBearerTokenInterceptor,
  provideKeycloak,
  withAutoRefreshToken,
} from 'keycloak-angular';
import { routes } from './app.routes';
import { AppTitleStrategy } from './core/app-title-strategy';
import { KEYCLOAK_CONFIG, sessionExpiredInterceptor } from './core/auth';

registerLocaleData(localeFr);

/**
 * #71: the access token goes to the API only (/SpringMVC/..., same origin, proxied to the Gateway by nginx or
 * ng serve), never to another host.
 */
const apiOnly = createInterceptorCondition<IncludeBearerTokenCondition>({
  urlPattern: /^\/SpringMVC\//i,
});

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // #71: Keycloak (OpenID Connect) before anything else. login-required: without a session the browser goes to
    // Keycloak's login page and the app starts once logged in. Authorization Code flow with PKCE (S256), the public
    // client achat-front has no secret. No login iframe (third-party cookies are blocked by browsers).
    // Token refresh: refreshed while the user is active; after 30 min without activity (Keycloak's session idle
    // timeout of the realm) the user is logged out.
    provideKeycloak({
      config: KEYCLOAK_CONFIG,
      initOptions: {
        onLoad: 'login-required',
        pkceMethod: 'S256',
        checkLoginIframe: false,
      },
      features: [withAutoRefreshToken({ onInactivityTimeout: 'logout', sessionTimeout: 30 * 60 * 1000 })],
      providers: [AutoRefreshTokenService, UserActivityService],
    }),
    provideRouter(routes, withComponentInputBinding()),
    { provide: TitleStrategy, useClass: AppTitleStrategy },
    // The API is called on relative URLs (/SpringMVC/...): proxied by `ng serve` locally, by nginx in the image.
    // includeBearerTokenInterceptor: "Authorization: Bearer <token>" (refreshed first if about to expire).
    provideHttpClient(withFetch(), withInterceptors([includeBearerTokenInterceptor, sessionExpiredInterceptor])),
    { provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG, useValue: [apiOnly] },
    provideNativeDateAdapter(),
    { provide: LOCALE_ID, useValue: 'fr-FR' },
    { provide: MAT_DATE_LOCALE, useValue: 'fr-FR' },
  ],
};
