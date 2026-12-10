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
import { CategorieProduit } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { FieldDef } from '../../shared/entity-form-dialog';
import { confirmAction, matches, openForm } from '../../shared/crud';

const CATEGORIE_FIELDS: FieldDef[] = [
  { key: 'codeCategorie', label: 'Code', type: 'text', required: true },
  { key: 'libelleCategorie', label: 'Libellé', type: 'text', required: true },
];

@Component({
  selector: 'app-categories',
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
      <app-page-header icon="category" title="Catégories de produits" subtitle="Classement des produits par famille" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="code ou libellé" />
        </mat-form-field>
        @if (auth.isAdmin()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouvelle catégorie</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="codeCategorie">
            <th mat-header-cell *matHeaderCellDef>Code</th>
            <td mat-cell *matCellDef="let c">{{ c.codeCategorie }}</td>
          </ng-container>
          <ng-container matColumnDef="libelleCategorie">
            <th mat-header-cell *matHeaderCellDef>Libellé</th>
            <td mat-cell *matCellDef="let c">{{ c.libelleCategorie }}</td>
          </ng-container>
          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let c" class="actions-cell">
              @if (auth.isAdmin()) {
                <button mat-icon-button matTooltip="Modifier" (click)="edit(c)"><mat-icon>edit</mat-icon></button>
                <button mat-icon-button matTooltip="Supprimer" (click)="remove(c)"><mat-icon>delete</mat-icon></button>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>category</mat-icon><p>Aucune catégorie</p></div>
        }
      </div>
    </div>
  `,
})
export class Categories {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['codeCategorie', 'libelleCategorie', 'actions'];
  protected readonly rows = signal<CategorieProduit[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((c) => matches(this.filter(), c.codeCategorie, c.libelleCategorie)),
  );

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .categories()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error('Chargement des catégories', err),
      });
  }

  add(): void {
    openForm(this.dialog, { title: 'Nouvelle catégorie', fields: CATEGORIE_FIELDS })
      .pipe(switchMap((value) => this.api.addCategorie(value as unknown as CategorieProduit)))
      .subscribe({
        next: () => this.done('Catégorie ajoutée'),
        error: (err) => this.notifier.error('Ajout de la catégorie', err),
      });
  }

  edit(c: CategorieProduit): void {
    openForm(this.dialog, { title: `Modifier ${c.codeCategorie}`, fields: CATEGORIE_FIELDS, value: { ...c } })
      .pipe(
        switchMap((value) =>
          this.api.updateCategorie({ ...(value as unknown as CategorieProduit), idCategorieProduit: c.idCategorieProduit }),
        ),
      )
      .subscribe({
        next: () => this.done('Catégorie modifiée'),
        error: (err) => this.notifier.error('Modification de la catégorie', err),
      });
  }

  remove(c: CategorieProduit): void {
    confirmAction(this.dialog, { title: 'Supprimer la catégorie', message: `Supprimer ${c.codeCategorie} — ${c.libelleCategorie} ?` })
      .pipe(switchMap(() => this.api.deleteCategorie(c.idCategorieProduit!)))
      .subscribe({
        next: () => this.done('Catégorie supprimée'),
        error: (err) => this.notifier.error('Suppression de la catégorie', err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
