import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { BreakpointObserver } from '@angular/cdk/layout';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatListModule } from '@angular/material/list';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ApiStatus } from './core/api-status';
import { Auth } from './core/auth';
import { ServicesStatus, shortName } from './core/services-status';

interface NavItem {
  path: string;
  label: string;
  icon: string;
}

@Component({
  selector: 'app-root',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatToolbarModule,
    MatSidenavModule,
    MatListModule,
    MatIconModule,
    MatButtonModule,
    MatTooltipModule,
  ],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly apiStatus = inject(ApiStatus);
  protected readonly servicesStatus = inject(ServicesStatus);
  protected readonly auth = inject(Auth);
  protected readonly shortName = shortName;

  /** Narrow screens: the sidenav becomes an overlay opened from the menu button. */
  protected readonly compact = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 899px)')
      .pipe(map((state) => state.matches)),
    { initialValue: false },
  );

  protected readonly nav: NavItem[] = [
    { path: '/tableau-de-bord', label: 'Tableau de bord', icon: 'dashboard' },
    { path: '/produits', label: 'Produits', icon: 'inventory_2' },
    { path: '/stocks', label: 'Stocks', icon: 'warehouse' },
    { path: '/categories', label: 'Catégories', icon: 'category' },
    { path: '/fournisseurs', label: 'Fournisseurs', icon: 'local_shipping' },
    { path: '/secteurs', label: "Secteurs d'activité", icon: 'business' },
    { path: '/operateurs', label: 'Opérateurs', icon: 'badge' },
    { path: '/factures', label: 'Factures', icon: 'receipt_long' },
    { path: '/reglements', label: 'Règlements', icon: 'payments' },
  ];

  constructor() {
    this.apiStatus.start();
    this.servicesStatus.start();
  }
}
