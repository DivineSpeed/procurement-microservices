import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DecimalPipe } from '@angular/common';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { startWith } from 'rxjs';
import { FactureRequest, Fournisseur, Produit } from '../../core/models';

export interface FactureFormData {
  fournisseurs: Fournisseur[];
  produits: Produit[];
}

type LineForm = FormGroup<{
  produitId: FormControl<number | null>;
  qteCommandee: FormControl<number | null>;
  pourcentageRemise: FormControl<number | null>;
}>;

/**
 * #71: the new invoice: a fournisseur and at least one line (produit, quantity, discount %), as facture-service
 * requires. The amounts are NOT entered: facture-service prices each line from produit-service (Feign). The total
 * shown here is an estimate from the catalogue's prices; the invoice's amount is the server's.
 */
@Component({
  selector: 'app-facture-form-dialog',
  imports: [
    ReactiveFormsModule,
    DecimalPipe,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatTooltipModule,
  ],
  template: `
    <h2 mat-dialog-title>Nouvelle facture</h2>
    <form [formGroup]="form" (ngSubmit)="submit()">
      <mat-dialog-content class="facture-form">
        <mat-form-field appearance="outline" class="fournisseur">
          <mat-label>Fournisseur</mat-label>
          <mat-select formControlName="fournisseurId">
            @for (f of data.fournisseurs; track f.idFournisseur) {
              <mat-option [value]="f.idFournisseur">{{ f.code }} — {{ f.libelle }}</mat-option>
            }
          </mat-select>
          @if (!data.fournisseurs.length) {
            <mat-hint>Aucun fournisseur : créez-en un dans l'écran Fournisseurs</mat-hint>
          }
          <mat-error>Le fournisseur est obligatoire</mat-error>
        </mat-form-field>

        <div class="lines-title">Lignes</div>
        <div formArrayName="lignes">
          @for (line of lignes.controls; track line; let i = $index) {
            <div class="line" [formGroupName]="i">
              <mat-form-field appearance="outline" class="produit">
                <mat-label>Produit</mat-label>
                <mat-select formControlName="produitId">
                  @for (p of data.produits; track p.idProduit) {
                    <mat-option [value]="p.idProduit">{{ p.codeProduit }} — {{ p.libelleProduit }} ({{ p.prix | number: '1.3-3' }} DT)</mat-option>
                  }
                </mat-select>
                <mat-error>Produit obligatoire</mat-error>
              </mat-form-field>
              <mat-form-field appearance="outline" class="qte">
                <mat-label>Quantité</mat-label>
                <input matInput type="number" min="1" step="1" formControlName="qteCommandee" />
                <mat-error>≥ 1</mat-error>
              </mat-form-field>
              <mat-form-field appearance="outline" class="remise">
                <mat-label>Remise %</mat-label>
                <input matInput type="number" min="0" max="100" formControlName="pourcentageRemise" />
                <mat-error>0 à 100</mat-error>
              </mat-form-field>
              <button mat-icon-button type="button" matTooltip="Retirer la ligne" [disabled]="lignes.length === 1" (click)="removeLine(i)">
                <mat-icon>remove_circle_outline</mat-icon>
              </button>
            </div>
          }
        </div>
        <button mat-stroked-button type="button" (click)="addLine()"><mat-icon>add</mat-icon> Ajouter une ligne</button>

        <p class="estimate">
          Total estimé : <strong>{{ estimate() | number: '1.3-3' }} DT</strong>
          <span class="note">— calculé par le serveur à partir des prix de produit-service</span>
        </p>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit" [disabled]="form.invalid">Créer la facture</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .facture-form { display: flex; flex-direction: column; gap: 4px; min-width: min(640px, 80vw); }
    .lines-title { font: var(--mat-sys-title-small); margin: 4px 0; }
    .line { display: flex; gap: 8px; align-items: flex-start; }
    .produit { flex: 1 1 auto; }
    .qte, .remise { width: 110px; }
    .estimate { margin: 12px 0 0; }
    .note { opacity: 0.7; font: var(--mat-sys-body-small); }
  `,
})
export class FactureFormDialog {
  protected readonly data = inject<FactureFormData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject(MatDialogRef<FactureFormDialog, FactureRequest>);

  protected readonly form = new FormGroup({
    fournisseurId: new FormControl<number | null>(null, Validators.required),
    lignes: new FormArray<LineForm>([newLine()], Validators.minLength(1)),
  });

  protected get lignes(): FormArray<LineForm> {
    return this.form.controls.lignes;
  }

  private readonly values = toSignal(this.form.valueChanges.pipe(startWith(this.form.value)), {
    initialValue: this.form.value,
  });

  /** Catalogue price x quantity - discount, over the complete lines */
  protected readonly estimate = computed(() => estimateTotal(this.values().lignes ?? [], this.data.produits));

  protected addLine(): void {
    this.lignes.push(newLine());
  }

  protected removeLine(index: number): void {
    if (this.lignes.length > 1) {
      this.lignes.removeAt(index);
    }
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.dialogRef.close(toRequest(this.form.getRawValue()));
  }
}

function newLine(): LineForm {
  return new FormGroup({
    produitId: new FormControl<number | null>(null, Validators.required),
    qteCommandee: new FormControl<number | null>(1, [Validators.required, Validators.min(1)]),
    pourcentageRemise: new FormControl<number | null>(0, [Validators.min(0), Validators.max(100)]),
  });
}

type LineValue = { produitId?: number | null; qteCommandee?: number | null; pourcentageRemise?: number | null };

/** The estimate of the form (exported for the tests) */
export function estimateTotal(lines: LineValue[], produits: Produit[]): number {
  return lines.reduce((sum, l) => {
    const produit = produits.find((p) => p.idProduit === l.produitId);
    if (!produit || !l.qteCommandee) {
      return sum;
    }
    const brut = produit.prix * l.qteCommandee;
    return sum + brut - (brut * (l.pourcentageRemise ?? 0)) / 100;
  }, 0);
}

/** The body of POST /facture/add-facture (exported for the tests) */
export function toRequest(value: { fournisseurId: number | null; lignes: LineValue[] }): FactureRequest {
  return {
    fournisseurId: value.fournisseurId as number,
    detailsFacture: value.lignes.map((l) => ({
      produitId: l.produitId as number,
      qteCommandee: Number(l.qteCommandee),
      pourcentageRemise: Number(l.pourcentageRemise ?? 0),
    })),
  };
}
