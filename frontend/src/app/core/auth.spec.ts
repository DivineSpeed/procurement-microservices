import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { KEYCLOAK_EVENT_SIGNAL, KeycloakEvent, KeycloakEventType } from 'keycloak-angular';
import Keycloak from 'keycloak-js';
import { Auth } from './auth';

/** #71: Auth reads the Keycloak instance; here a stand-in with a token's claims and realm roles. */
describe('Auth', () => {
  const events = signal<KeycloakEvent>({ type: KeycloakEventType.KeycloakAngularInit });
  let roles: string[];
  let claims: Record<string, unknown>;
  const fakeKeycloak = {
    get tokenParsed() {
      return claims;
    },
    hasRealmRole: (role: string) => roles.includes(role),
    logout: vi.fn(() => Promise.resolve()),
    login: vi.fn(() => Promise.resolve()),
  };

  beforeEach(() => {
    roles = ['user'];
    claims = { preferred_username: 'achat-user', given_name: 'Youssef', family_name: 'User' };
    TestBed.configureTestingModule({
      providers: [
        { provide: Keycloak, useValue: fakeKeycloak },
        { provide: KEYCLOAK_EVENT_SIGNAL, useValue: events },
      ],
    });
  });

  it('exposes the username, the display name and the user role', () => {
    const auth = TestBed.inject(Auth);
    expect(auth.username()).toBe('achat-user');
    expect(auth.displayName()).toBe('Youssef User');
    expect(auth.isUser()).toBe(true);
    expect(auth.isAdmin()).toBe(false);
    expect(auth.roleLabel()).toBe('user');
    expect(auth.canCreateFacturesAndReglements()).toBe(true);
  });

  it('recomputes after a Keycloak event (e.g. another login)', () => {
    const auth = TestBed.inject(Auth);
    expect(auth.isAdmin()).toBe(false);

    roles = ['admin'];
    claims = { preferred_username: 'achat-admin' };
    events.set({ type: KeycloakEventType.AuthSuccess });

    expect(auth.isAdmin()).toBe(true);
    expect(auth.roleLabel()).toBe('admin');
    expect(auth.displayName()).toBe('achat-admin');
  });

  it('a token without the app roles can create nothing', () => {
    roles = [];
    events.set({ type: KeycloakEventType.AuthRefreshSuccess });
    const auth = TestBed.inject(Auth);
    expect(auth.canCreateFacturesAndReglements()).toBe(false);
    expect(auth.roleLabel()).toBe('aucun rôle');
  });

  it('logs out back to the front', () => {
    TestBed.inject(Auth).logout();
    expect(fakeKeycloak.logout).toHaveBeenCalledWith({ redirectUri: window.location.origin });
  });
});
