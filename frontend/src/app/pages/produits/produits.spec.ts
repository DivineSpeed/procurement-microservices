import { LOCALE_ID, signal } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AchatApi } from '../../core/achat-api';
import { Auth } from '../../core/auth';
import { Produit } from '../../core/models';
import { Produits } from './produits';

const ROWS: Produit[] = [
  {
    idProduit: 1,
    codeProduit: 'P1',
    libelleProduit: 'Ecran 27 pouces',
    prix: 350,
    dateCreation: '2026-10-27',
    libelleStock: 'Depot Tunis',
    libelleCategorie: 'Informatique',
  },
  { idProduit: 2, codeProduit: 'P2', libelleProduit: 'Clavier', prix: 80 },
];

registerLocaleData(localeFr);

describe('Produits page', () => {
  // #71: the logged-in user's role, as the Auth service exposes it
  const isAdmin = signal(true);

  beforeEach(async () => {
    isAdmin.set(true);
    await TestBed.configureTestingModule({
      imports: [Produits],
      providers: [
        { provide: AchatApi, useValue: { produits: () => of(ROWS) } },
        { provide: Auth, useValue: { isAdmin } },
        { provide: LOCALE_ID, useValue: 'fr-FR' },
      ],
    }).compileComponents();
  });

  it('loads and renders one table row per produit', async () => {
    const fixture = TestBed.createComponent(Produits);
    await fixture.whenStable();
    const rows = (fixture.nativeElement as HTMLElement).querySelectorAll('tr.mat-mdc-row');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Ecran 27 pouces');
    expect(rows[0].textContent).toContain('350,000 DT');
  });

  it('filters rows with the search box', async () => {
    const fixture = TestBed.createComponent(Produits);
    await fixture.whenStable();
    const input = (fixture.nativeElement as HTMLElement).querySelector('input') as HTMLInputElement;
    input.value = 'clav';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    const rows = (fixture.nativeElement as HTMLElement).querySelectorAll('tr.mat-mdc-row');
    expect(rows.length).toBe(1);
    expect(rows[0].textContent).toContain('Clavier');
  });

  it('shows the stock and the categorie of each produit (#71)', async () => {
    const fixture = TestBed.createComponent(Produits);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const headers = Array.from(el.querySelectorAll('th')).map((th) => th.textContent?.trim());
    expect(headers).toContain('Stock');
    expect(headers).toContain('Catégorie');
    const rows = el.querySelectorAll('tr.mat-mdc-row');
    expect(rows[0].textContent).toContain('Depot Tunis');
    expect(rows[0].textContent).toContain('Informatique');
    expect(rows[1].textContent).toContain('—');
  });

  it('shows the write actions to an admin only (#71)', async () => {
    const fixture = TestBed.createComponent(Produits);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Nouveau produit');
    expect(el.querySelectorAll('button[mattooltip="Affecter à une catégorie"]').length).toBe(2);

    isAdmin.set(false);
    await fixture.whenStable();
    expect(el.textContent).not.toContain('Nouveau produit');
    expect(el.querySelectorAll('td.actions-cell button').length).toBe(0);
  });
});
