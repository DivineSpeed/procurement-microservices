import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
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
import { Produit } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { FieldDef } from '../../shared/entity-form-dialog';
import { confirmAction, matches, openForm } from '../../shared/crud';

const PRODUIT_FIELDS: FieldDef[] = [
  { key: 'codeProduit', label: 'Code', type: 'text', required: true },
  { key: 'libelleProduit', label: 'Libellé', type: 'text', required: true },
  { key: 'prix', label: 'Prix (DT)', type: 'number', required: true, min: 0 },
  { key: 'dateCreation', label: 'Date de création', type: 'date' },
  { key: 'dateDerniereModification', label: 'Dernière modification', type: 'date' },
];

@Component({
  selector: 'app-produits',
  imports: [
    PageHeader,
    DatePipe,
    DecimalPipe,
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
      <app-page-header icon="inventory_2" title="Produits" subtitle="Catalogue des produits, prix et affectation aux stocks" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="code ou libellé" />
        </mat-form-field>
        @if (auth.isAdmin()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouveau produit</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="codeProduit">
            <th mat-header-cell *matHeaderCellDef>Code</th>
            <td mat-cell *matCellDef="let p">{{ p.codeProduit }}</td>
          </ng-container>
          <ng-container matColumnDef="libelleProduit">
            <th mat-header-cell *matHeaderCellDef>Libellé</th>
            <td mat-cell *matCellDef="let p">{{ p.libelleProduit }}</td>
          </ng-container>
          <ng-container matColumnDef="prix">
            <th mat-header-cell *matHeaderCellDef>Prix</th>
            <td mat-cell *matCellDef="let p">{{ p.prix | number: '1.3-3' }} DT</td>
          </ng-container>
          <ng-container matColumnDef="stock">
            <th mat-header-cell *matHeaderCellDef>Stock</th>
            <td mat-cell *matCellDef="let p">{{ p.libelleStock ?? '—' }}</td>
          </ng-container>
          <ng-container matColumnDef="categorie">
            <th mat-header-cell *matHeaderCellDef>Catégorie</th>
            <td mat-cell *matCellDef="let p">{{ p.libelleCategorie ?? '—' }}</td>
          </ng-container>
          <ng-container matColumnDef="dateCreation">
            <th mat-header-cell *matHeaderCellDef>Créé le</th>
            <td mat-cell *matCellDef="let p">{{ p.dateCreation | date: 'dd/MM/yyyy' }}</td>
          </ng-container>
          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let p" class="actions-cell">
              @if (auth.isAdmin()) {
                <button mat-icon-button matTooltip="Modifier" (click)="edit(p)"><mat-icon>edit</mat-icon></button>
                <button mat-icon-button matTooltip="Affecter à un stock" (click)="assignStock(p)"><mat-icon>warehouse</mat-icon></button>
                <button mat-icon-button matTooltip="Affecter à une catégorie" (click)="assignCategorie(p)"><mat-icon>category</mat-icon></button>
                <button mat-icon-button matTooltip="Supprimer" (click)="remove(p)"><mat-icon>delete</mat-icon></button>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>inventory_2</mat-icon><p>Aucun produit</p></div>
        }
      </div>
    </div>
  `,
})
export class Produits {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['codeProduit', 'libelleProduit', 'prix', 'stock', 'categorie', 'dateCreation', 'actions'];
  protected readonly rows = signal<Produit[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((p) => matches(this.filter(), p.codeProduit, p.libelleProduit, p.libelleStock, p.libelleCategorie)),
  );

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .produits()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error('Chargement des produits', err),
      });
  }

  add(): void {
    openForm(this.dialog, { title: 'Nouveau produit', fields: PRODUIT_FIELDS })
      .pipe(switchMap((value) => this.api.addProduit(value as unknown as Produit)))
      .subscribe({
        next: () => this.done('Produit ajouté'),
        error: (err) => this.notifier.error("Ajout du produit", err),
      });
  }

  edit(p: Produit): void {
    openForm(this.dialog, { title: `Modifier ${p.codeProduit}`, fields: PRODUIT_FIELDS, value: { ...p } })
      .pipe(switchMap((value) => this.api.updateProduit({ ...(value as unknown as Produit), idProduit: p.idProduit })))
      .subscribe({
        next: () => this.done('Produit modifié'),
        error: (err) => this.notifier.error('Modification du produit', err),
      });
  }

  assignStock(p: Produit): void {
    this.api
      .stocks()
      .pipe(
        switchMap((stocks) =>
          openForm(this.dialog, {
            title: `Affecter ${p.codeProduit} à un stock`,
            submitLabel: 'Affecter',
            fields: [
              {
                key: 'idStock',
                label: 'Stock',
                type: 'select',
                required: true,
                options: stocks.map((s) => ({ value: s.idStock, label: `${s.libelleStock} (qté ${s.qte})` })),
                hint: stocks.length ? undefined : "Aucun stock : créez-en un dans l'écran Stocks",
              },
            ],
          }),
        ),
        switchMap((value) => this.api.assignProduitToStock(p.idProduit!, value['idStock'] as number)),
      )
      .subscribe({
        next: () => this.done(`${p.codeProduit} affecté au stock`),
        error: (err) => this.notifier.error("Affectation au stock", err),
      });
  }

  /** #71: the CQRS command of Phase 7 (PUT /produit/assignProduitToCategorie/{id}/{idCategorie}) */
  assignCategorie(p: Produit): void {
    this.api
      .categories()
      .pipe(
        switchMap((categories) =>
          openForm(this.dialog, {
            title: `Affecter ${p.codeProduit} à une catégorie`,
            submitLabel: 'Affecter',
            value: { idCategorieProduit: p.idCategorieProduit ?? null },
            fields: [
              {
                key: 'idCategorieProduit',
                label: 'Catégorie',
                type: 'select',
                required: true,
                options: categories.map((c) => ({ value: c.idCategorieProduit, label: `${c.codeCategorie} — ${c.libelleCategorie}` })),
                hint: categories.length ? undefined : "Aucune catégorie : créez-en une dans l'écran Catégories",
              },
            ],
          }),
        ),
        switchMap((value) => this.api.assignProduitToCategorie(p.idProduit!, value['idCategorieProduit'] as number)),
      )
      .subscribe({
        next: () => this.done(`${p.codeProduit} affecté à la catégorie`),
        error: (err) => this.notifier.error('Affectation à la catégorie', err),
      });
  }

  remove(p: Produit): void {
    confirmAction(this.dialog, { title: 'Supprimer le produit', message: `Supprimer ${p.codeProduit} — ${p.libelleProduit} ?` })
      .pipe(switchMap(() => this.api.deleteProduit(p.idProduit!)))
      .subscribe({
        next: () => this.done('Produit supprimé'),
        error: (err) => this.notifier.error('Suppression du produit', err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
