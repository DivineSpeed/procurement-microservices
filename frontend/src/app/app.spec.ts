import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BreakpointObserver } from '@angular/cdk/layout';
import { of } from 'rxjs';
import { App } from './app';
import { ApiStatus, ApiState } from './core/api-status';
import { Auth } from './core/auth';
import { ServicesStatus } from './core/services-status';
import { ServiceStatus } from './core/models';

describe('App shell', () => {
  const state = signal<ApiState>('up');
  const services = signal<ServiceStatus[] | null>(null);
  const logout = vi.fn();

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        { provide: ApiStatus, useValue: { state, start: () => undefined } },
        { provide: ServicesStatus, useValue: { services, start: () => undefined } },
        {
          provide: Auth,
          useValue: {
            username: signal('achat-user'),
            displayName: signal('Youssef User'),
            isAdmin: signal(false),
            roleLabel: signal('user'),
            logout,
          },
        },
        // jsdom has no matchMedia: desktop layout
        { provide: BreakpointObserver, useValue: { observe: () => of({ matches: false, breakpoints: {} }) } },
      ],
    }).compileComponents();
  });

  it('renders the toolbar and one navigation link per module', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.brand')?.textContent).toContain('Achat');
    // Title span only: the link text also contains the icon's ligature name
    const links = Array.from(el.querySelectorAll('a[mat-list-item] [matListItemTitle]')).map((t) => t.textContent?.trim());
    expect(links.length).toBe(9);
    expect(links).toContain('Produits');
    expect(links).toContain('Règlements');
  });

  it('shows the API status chip', async () => {
    const fixture = TestBed.createComponent(App);
    state.set('up');
    await fixture.whenStable();
    const chip = (fixture.nativeElement as HTMLElement).querySelector('.api-chip') as HTMLElement;
    expect(chip.classList).toContain('up');
    expect(chip.textContent).toContain('API disponible');

    state.set('down');
    await fixture.whenStable();
    expect(chip.classList).toContain('down');
    expect(chip.textContent).toContain('API indisponible');
  });

  it('shows the logged-in user, the role and a logout button (#71)', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.user')?.textContent).toContain('Youssef User');
    expect(el.querySelector('.user .role')?.textContent?.trim()).toBe('user');
    (el.querySelector('button[aria-label="Se déconnecter"]') as HTMLButtonElement).click();
    expect(logout).toHaveBeenCalled();
  });

  it('shows one chip per microservice with its instances (#71)', async () => {
    const fixture = TestBed.createComponent(App);
    services.set([
      { name: 'produit-service', instances: 2, ports: [8091, 8191] },
      { name: 'facture-service', instances: 0, ports: [] },
    ]);
    await fixture.whenStable();
    const chips = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.service-chip')) as HTMLElement[];
    expect(chips.length).toBe(2);
    expect(chips[0].textContent).toContain('produit');
    expect(chips[0].textContent).toContain('×2');
    expect(chips[0].classList).toContain('up');
    expect(chips[1].textContent).toContain('facture');
    expect(chips[1].classList).toContain('down');
  });
});
