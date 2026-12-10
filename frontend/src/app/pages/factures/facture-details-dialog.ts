import { Component, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { Facture, Fournisseur, Produit } from '../../core/models';
import { statutBadge } from './facture-statut';

export interface FactureDetailsData {
  facture: Facture;
  fournisseur?: Fournisseur;
  produits: Produit[];
}

/**
 * #71: one invoice as facture-service stored it: its fournisseur, its statut (and why), and each line as priced
 * through Feign from produit-service (EN_ATTENTE: not priced yet, the job prices it when produit-service is back).
 */
@Component({
  selector: 'app-facture-details-dialog',
  imports: [MatDialogModule, MatTableModule, MatButtonModule, DatePipe, DecimalPipe],
  template: `
    <h2 mat-dialog-title>Facture #{{ f.idFacture }}</h2>
    <mat-dialog-content>
      <p>
        Fournisseur : <strong>{{ data.fournisseur ? data.fournisseur.code + ' — ' + data.fournisseur.libelle : (f.fournisseurId ?? '—') }}</strong><br />
        Date : {{ f.dateCreationFacture | date: 'dd/MM/yyyy HH:mm' }}<br />
        Statut : <span class="badge" [class]="badge.css">{{ badge.label }}</span>
        @if (f.motifStatut) { <span class="motif">— {{ f.motifStatut }}</span> }
      </p>
      @if (lines.length) {
        <table mat-table [dataSource]="lines" class="lines">
          <ng-container matColumnDef="produit">
            <th mat-header-cell *matHeaderCellDef>Produit</th>
            <td mat-cell *matCellDef="let l">{{ produitLabel(l.produitId) }}</td>
          </ng-container>
          <ng-container matColumnDef="qte">
            <th mat-header-cell *matHeaderCellDef>Qté</th>
            <td mat-cell *matCellDef="let l">{{ l.qteCommandee }}</td>
          </ng-container>
          <ng-container matColumnDef="remise">
            <th mat-header-cell *matHeaderCellDef>Remise</th>
            <td mat-cell *matCellDef="let l">{{ l.pourcentageRemise ?? 0 }} % ({{ l.montantRemise ?? 0 | number: '1.3-3' }} DT)</td>
          </ng-container>
          <ng-container matColumnDef="total">
            <th mat-header-cell *matHeaderCellDef>Total ligne</th>
            <td mat-cell *matCellDef="let l">{{ l.prixTotalDetail ?? 0 | number: '1.3-3' }} DT</td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
      } @else {
        <p class="motif">Aucune ligne (facture créée avant que les lignes soient obligatoires).</p>
      }
      <p class="totals">
        Montant : <strong>{{ f.montantFacture | number: '1.3-3' }} DT</strong> — remise {{ f.montantRemise | number: '1.3-3' }} DT
      </p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-flat-button mat-dialog-close>Fermer</button>
    </mat-dialog-actions>
  `,
  styles: `
    .lines { min-width: min(560px, 80vw); }
    .motif { opacity: 0.75; }
    .totals { margin-top: 12px; }
  `,
})
export class FactureDetailsDialog {
  protected readonly data = inject<FactureDetailsData>(MAT_DIALOG_DATA);
  protected readonly f = this.data.facture;
  protected readonly lines = this.f.detailsFacture ?? [];
  protected readonly badge = statutBadge(this.f);
  protected readonly columns = ['produit', 'qte', 'remise', 'total'];

  protected produitLabel(id: number): string {
    const p = this.data.produits.find((x) => x.idProduit === id);
    return p ? `${p.codeProduit} — ${p.libelleProduit}` : `Produit ${id}`;
  }
}
