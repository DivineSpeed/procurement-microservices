import { Component, computed, inject, signal } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { finalize, switchMap } from 'rxjs';
import { AchatApi } from '../../core/achat-api';
import { Auth } from '../../core/auth';
import { Stock } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { FieldDef } from '../../shared/entity-form-dialog';
import { confirmAction, matches, openForm } from '../../shared/crud';

const STOCK_FIELDS: FieldDef[] = [
  { key: 'libelleStock', label: 'Libellé', type: 'text', required: true },
  { key: 'qte', label: 'Quantité', type: 'number', required: true, min: 0 },
  { key: 'qteMin', label: 'Quantité minimale', type: 'number', required: true, min: 0 },
];

@Component({
  selector: 'app-stocks',
  imports: [
    PageHeader,
    MatTableModule,
    MatButtonModule,
    MatIconModule,
    MatTooltipModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressBarModule,
  ],
  template: `
    <div class="page">
      <app-page-header icon="warehouse" title="Stocks" subtitle="QuantitÃ©s disponibles et seuils minimaux" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="libellé" />
        </mat-form-field>
        @if (auth.isAdmin()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouveau stock</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="libelleStock">
            <th mat-header-cell *matHeaderCellDef>Libellé</th>
            <td mat-cell *matCellDef="let s">{{ s.libelleStock }}</td>
          </ng-container>
          <ng-container matColumnDef="qte">
            <th mat-header-cell *matHeaderCellDef>Quantité</th>
            <td mat-cell *matCellDef="let s">{{ s.qte }}</td>
          </ng-container>
          <ng-container matColumnDef="qteMin">
            <th mat-header-cell *matHeaderCellDef>Minimum</th>
            <td mat-cell *matCellDef="let s">{{ s.qteMin }}</td>
          </ng-container>
          <ng-container matColumnDef="etat">
            <th mat-header-cell *matHeaderCellDef>État</th>
            <td mat-cell *matCellDef="let s">
              @if (s.qte < s.qteMin) {
                <span class="badge warn">Sous le minimum</span>
              } @else {
                <span class="badge ok">OK</span>
              }
            </td>
          </ng-container>
          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let s" class="actions-cell">
              @if (auth.isAdmin()) {
                <button mat-icon-button matTooltip="Modifier" (click)="edit(s)"><mat-icon>edit</mat-icon></button>
                <button mat-icon-button matTooltip="Supprimer" (click)="remove(s)"><mat-icon>delete</mat-icon></button>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>warehouse</mat-icon><p>Aucun stock</p></div>
        }
      </div>
    </div>
  `,
})
export class Stocks {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['libelleStock', 'qte', 'qteMin', 'etat', 'actions'];
  protected readonly rows = signal<Stock[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() => this.rows().filter((s) => matches(this.filter(), s.libelleStock)));

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .stocks()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error('Chargement des stocks', err),
      });
  }

  add(): void {
    openForm(this.dialog, { title: 'Nouveau stock', fields: STOCK_FIELDS })
      .pipe(switchMap((value) => this.api.addStock(value as unknown as Stock)))
      .subscribe({
        next: () => this.done('Stock ajouté'),
        error: (err) => this.notifier.error('Ajout du stock', err),
      });
  }

  edit(s: Stock): void {
    openForm(this.dialog, { title: `Modifier ${s.libelleStock}`, fields: STOCK_FIELDS, value: { ...s } })
      .pipe(switchMap((value) => this.api.updateStock({ ...(value as unknown as Stock), idStock: s.idStock })))
      .subscribe({
        next: () => this.done('Stock modifié'),
        error: (err) => this.notifier.error('Modification du stock', err),
      });
  }

  remove(s: Stock): void {
    confirmAction(this.dialog, { title: 'Supprimer le stock', message: `Supprimer le stock « ${s.libelleStock} » ?` })
      .pipe(switchMap(() => this.api.deleteStock(s.idStock!)))
      .subscribe({
        next: () => this.done('Stock supprimé'),
        error: (err) => this.notifier.error('Suppression du stock', err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
