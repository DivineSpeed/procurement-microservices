import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { MatDialog } from '@angular/material/dialog';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { finalize, switchMap } from 'rxjs';
import { AchatApi } from '../../core/achat-api';
import { Auth } from '../../core/auth';
import { Reglement } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { matches, openForm } from '../../shared/crud';

@Component({
  selector: 'app-reglements',
  imports: [
    PageHeader,
    DatePipe,
    DecimalPipe,
    MatTableModule,
    MatButtonModule,
    MatIconModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressBarModule,
  ],
  template: `
    <div class="page">
      <app-page-header icon="payments" title="Règlements" subtitle="Paiements enregistrÃ©s sur les factures" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="n° de facture" />
        </mat-form-field>
        @if (auth.canCreateFacturesAndReglements()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouveau règlement</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="idReglement">
            <th mat-header-cell *matHeaderCellDef>N°</th>
            <td mat-cell *matCellDef="let r">#{{ r.idReglement }}</td>
          </ng-container>
          <ng-container matColumnDef="factureId">
            <th mat-header-cell *matHeaderCellDef>Facture</th>
            <td mat-cell *matCellDef="let r">{{ r.factureId ? '#' + r.factureId : '—' }}</td>
          </ng-container>
          <ng-container matColumnDef="montantPaye">
            <th mat-header-cell *matHeaderCellDef>Payé</th>
            <td mat-cell *matCellDef="let r">{{ r.montantPaye | number: '1.3-3' }} DT</td>
          </ng-container>
          <ng-container matColumnDef="montantRestant">
            <th mat-header-cell *matHeaderCellDef>Restant</th>
            <td mat-cell *matCellDef="let r">{{ r.montantRestant | number: '1.3-3' }} DT</td>
          </ng-container>
          <ng-container matColumnDef="dateReglement">
            <th mat-header-cell *matHeaderCellDef>Date</th>
            <td mat-cell *matCellDef="let r">{{ r.dateReglement | date: 'dd/MM/yyyy' }}</td>
          </ng-container>
          <ng-container matColumnDef="payee">
            <th mat-header-cell *matHeaderCellDef>Statut</th>
            <td mat-cell *matCellDef="let r">
              @if (r.payee) {
                <span class="badge ok">Soldé</span>
              } @else {
                <span class="badge warn">Partiel</span>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>payments</mat-icon><p>Aucun règlement</p></div>
        }
      </div>
    </div>
  `,
})
export class Reglements {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['idReglement', 'factureId', 'montantPaye', 'montantRestant', 'dateReglement', 'payee'];
  protected readonly rows = signal<Reglement[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((r) => matches(this.filter(), `#${r.factureId}`, r.factureId, `#${r.idReglement}`)),
  );

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .reglements()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error('Chargement des règlements', err),
      });
  }

  add(): void {
    this.api
      .factures()
      .pipe(
        switchMap((factures) =>
          openForm(this.dialog, {
            title: 'Nouveau règlement',
            value: { payee: false },
            fields: [
              {
                key: 'factureId',
                label: 'Facture',
                type: 'select',
                required: true,
                options: factures
                  .filter((f) => !f.archivee)
                  .map((f) => ({ value: f.idFacture, label: `#${f.idFacture} — ${f.montantFacture} DT` })),
                hint: factures.length ? undefined : "Aucune facture : créez-en une dans l'écran Factures",
              },
              { key: 'montantPaye', label: 'Montant payé (DT)', type: 'number', required: true, min: 0 },
              { key: 'montantRestant', label: 'Montant restant (DT)', type: 'number', required: true, min: 0 },
              { key: 'dateReglement', label: 'Date du règlement', type: 'date', required: true },
              { key: 'payee', label: 'Facture soldée', type: 'checkbox' },
            ],
          }),
        ),
        switchMap((value) => this.api.addReglement(value as unknown as Reglement)),
      )
      .subscribe({
        next: () => {
          this.notifier.success('Règlement enregistré');
          this.load();
        },
        error: (err) => this.notifier.error('Ajout du règlement', err),
      });
  }
}
