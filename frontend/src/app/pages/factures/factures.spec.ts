import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Produit } from '../../core/models';
import { FactureFormDialog, estimateTotal, toRequest } from './facture-form-dialog';
import { statutBadge } from './facture-statut';

const PRODUITS: Produit[] = [
  { idProduit: 1, codeProduit: 'P1', libelleProduit: 'Ecran', prix: 300 },
  { idProduit: 2, codeProduit: 'P2', libelleProduit: 'Clavier', prix: 80 },
];

/** #71: the invoice form (a fournisseur + at least one line) and the statut shown in the list */
describe('Facture form', () => {
  it('estimates the total from the catalogue prices, discounts included', () => {
    const total = estimateTotal(
      [
        { produitId: 1, qteCommandee: 2, pourcentageRemise: 10 }, // 600 - 60
        { produitId: 2, qteCommandee: 1, pourcentageRemise: 0 }, // 80
        { produitId: null, qteCommandee: 3 }, // incomplete: ignored
      ],
      PRODUITS,
    );
    expect(total).toBe(620);
  });

  it('builds the body facture-service expects', () => {
    expect(
      toRequest({ fournisseurId: 4, lignes: [{ produitId: 1, qteCommandee: 2, pourcentageRemise: null }] }),
    ).toEqual({ fournisseurId: 4, detailsFacture: [{ produitId: 1, qteCommandee: 2, pourcentageRemise: 0 }] });
  });

  it('needs a fournisseur and a complete line before it can be sent', async () => {
    const close = vi.fn();
    await TestBed.configureTestingModule({
      imports: [FactureFormDialog],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: { fournisseurs: [{ idFournisseur: 4, code: 'F4', libelle: 'Sotudis', categorieFournisseur: 'ORDINAIRE' }], produits: PRODUITS } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(FactureFormDialog);
    await fixture.whenStable();
    // the component's form, through its protected members (test only)
    const component = fixture.componentInstance as unknown as {
      form: { invalid: boolean; controls: { fournisseurId: { setValue(v: number): void }; lignes: { at(i: number): { patchValue(v: object): void }; length: number } } };
      addLine(): void;
      removeLine(i: number): void;
      submit(): void;
    };

    expect(component.form.invalid).toBe(true);
    component.submit();
    expect(close).not.toHaveBeenCalled();

    component.form.controls.fournisseurId.setValue(4);
    component.form.controls.lignes.at(0).patchValue({ produitId: 1, qteCommandee: 0 });
    expect(component.form.invalid).toBe(true); // quantity 0

    component.form.controls.lignes.at(0).patchValue({ qteCommandee: 2, pourcentageRemise: 10 });
    component.removeLine(0); // the only line cannot be removed
    expect(component.form.controls.lignes.length).toBe(1);
    expect(component.form.invalid).toBe(false);

    component.submit();
    expect(close).toHaveBeenCalledWith({
      fournisseurId: 4,
      detailsFacture: [{ produitId: 1, qteCommandee: 2, pourcentageRemise: 10 }],
    });
  });
});

describe('statutBadge', () => {
  it('shows the statut of facture-service, a cancelled invoice first', () => {
    expect(statutBadge({ montantFacture: 0, montantRemise: 0, statut: 'EN_ATTENTE' })).toEqual({ label: 'En attente', css: 'pending' });
    expect(statutBadge({ montantFacture: 0, montantRemise: 0, statut: 'REJETEE' }).label).toBe('Rejetée');
    expect(statutBadge({ montantFacture: 0, montantRemise: 0, statut: 'VALIDEE' }).css).toBe('ok');
    expect(statutBadge({ montantFacture: 0, montantRemise: 0, statut: null }).label).toBe('Validée');
    expect(statutBadge({ montantFacture: 0, montantRemise: 0, statut: 'EN_ATTENTE', archivee: true }).label).toBe('Annulée');
  });
});
