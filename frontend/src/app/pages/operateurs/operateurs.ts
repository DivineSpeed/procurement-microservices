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
import { Operateur, OperateurRequest } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { FieldDef } from '../../shared/entity-form-dialog';
import { confirmAction, matches, openForm } from '../../shared/crud';

const NAME_FIELDS: FieldDef[] = [
  { key: 'nom', label: 'Nom', type: 'text', required: true },
  { key: 'prenom', label: 'Prénom', type: 'text', required: true },
];

// The password is required on creation; on update an empty password keeps the current one (backend rule)
const CREATE_FIELDS: FieldDef[] = [...NAME_FIELDS, { key: 'password', label: 'Mot de passe', type: 'password', required: true }];
const EDIT_FIELDS: FieldDef[] = [
  ...NAME_FIELDS,
  { key: 'password', label: 'Nouveau mot de passe', type: 'password', hint: 'Laisser vide pour conserver le mot de passe actuel' },
];

@Component({
  selector: 'app-operateurs',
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
      <app-page-header icon="badge" title="Opérateurs" subtitle="Utilisateurs chargÃ©s du suivi des factures" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="nom ou prénom" />
        </mat-form-field>
        @if (auth.isAdmin()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouvel opérateur</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="nom">
            <th mat-header-cell *matHeaderCellDef>Nom</th>
            <td mat-cell *matCellDef="let o">{{ o.nom }}</td>
          </ng-container>
          <ng-container matColumnDef="prenom">
            <th mat-header-cell *matHeaderCellDef>Prénom</th>
            <td mat-cell *matCellDef="let o">{{ o.prenom }}</td>
          </ng-container>
          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let o" class="actions-cell">
              @if (auth.isAdmin()) {
                <button mat-icon-button matTooltip="Modifier" (click)="edit(o)"><mat-icon>edit</mat-icon></button>
                <button mat-icon-button matTooltip="Supprimer" (click)="remove(o)"><mat-icon>delete</mat-icon></button>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>badge</mat-icon><p>Aucun opérateur</p></div>
        }
      </div>
    </div>
  `,
})
export class Operateurs {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['nom', 'prenom', 'actions'];
  protected readonly rows = signal<Operateur[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() => this.rows().filter((o) => matches(this.filter(), o.nom, o.prenom)));

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .operateurs()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error('Chargement des opérateurs', err),
      });
  }

  add(): void {
    openForm(this.dialog, { title: 'Nouvel opérateur', fields: CREATE_FIELDS })
      .pipe(switchMap((value) => this.api.addOperateur(value as unknown as OperateurRequest)))
      .subscribe({
        next: () => this.done('Opérateur ajouté'),
        error: (err) => this.notifier.error("Ajout de l'opérateur", err),
      });
  }

  edit(o: Operateur): void {
    openForm(this.dialog, { title: `Modifier ${o.prenom} ${o.nom}`, fields: EDIT_FIELDS, value: { ...o } })
      .pipe(switchMap((value) => this.api.updateOperateur({ ...(value as unknown as OperateurRequest), idOperateur: o.idOperateur })))
      .subscribe({
        next: () => this.done('Opérateur modifié'),
        error: (err) => this.notifier.error("Modification de l'opérateur", err),
      });
  }

  remove(o: Operateur): void {
    confirmAction(this.dialog, { title: "Supprimer l'opérateur", message: `Supprimer ${o.prenom} ${o.nom} ?` })
      .pipe(switchMap(() => this.api.deleteOperateur(o.idOperateur!)))
      .subscribe({
        next: () => this.done('Opérateur supprimé'),
        error: (err) => this.notifier.error("Suppression de l'opérateur", err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
