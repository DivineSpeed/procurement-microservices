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
import { SecteurActivite } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { FieldDef } from '../../shared/entity-form-dialog';
import { confirmAction, matches, openForm } from '../../shared/crud';

const SECTEUR_FIELDS: FieldDef[] = [
  { key: 'codeSecteurActivite', label: 'Code', type: 'text', required: true },
  { key: 'libelleSecteurActivite', label: 'Libellé', type: 'text', required: true },
];

@Component({
  selector: 'app-secteurs',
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
      <app-page-header icon="business" title="Secteurs d'activité" subtitle="Secteurs d'activitÃ© des fournisseurs" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="code ou libellé" />
        </mat-form-field>
        @if (auth.isAdmin()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouveau secteur</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="codeSecteurActivite">
            <th mat-header-cell *matHeaderCellDef>Code</th>
            <td mat-cell *matCellDef="let s">{{ s.codeSecteurActivite }}</td>
          </ng-container>
          <ng-container matColumnDef="libelleSecteurActivite">
            <th mat-header-cell *matHeaderCellDef>Libellé</th>
            <td mat-cell *matCellDef="let s">{{ s.libelleSecteurActivite }}</td>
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
          <div class="empty"><mat-icon>business</mat-icon><p>Aucun secteur d'activité</p></div>
        }
      </div>
    </div>
  `,
})
export class Secteurs {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['codeSecteurActivite', 'libelleSecteurActivite', 'actions'];
  protected readonly rows = signal<SecteurActivite[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((s) => matches(this.filter(), s.codeSecteurActivite, s.libelleSecteurActivite)),
  );

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .secteurs()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error("Chargement des secteurs d'activité", err),
      });
  }

  add(): void {
    openForm(this.dialog, { title: "Nouveau secteur d'activité", fields: SECTEUR_FIELDS })
      .pipe(switchMap((value) => this.api.addSecteur(value as unknown as SecteurActivite)))
      .subscribe({
        next: () => this.done('Secteur ajouté'),
        error: (err) => this.notifier.error('Ajout du secteur', err),
      });
  }

  edit(s: SecteurActivite): void {
    openForm(this.dialog, { title: `Modifier ${s.codeSecteurActivite}`, fields: SECTEUR_FIELDS, value: { ...s } })
      .pipe(
        switchMap((value) =>
          this.api.updateSecteur({ ...(value as unknown as SecteurActivite), idSecteurActivite: s.idSecteurActivite }),
        ),
      )
      .subscribe({
        next: () => this.done('Secteur modifié'),
        error: (err) => this.notifier.error('Modification du secteur', err),
      });
  }

  remove(s: SecteurActivite): void {
    confirmAction(this.dialog, {
      title: 'Supprimer le secteur',
      message: `Supprimer ${s.codeSecteurActivite} — ${s.libelleSecteurActivite} ?`,
    })
      .pipe(switchMap(() => this.api.deleteSecteur(s.idSecteurActivite!)))
      .subscribe({
        next: () => this.done('Secteur supprimé'),
        error: (err) => this.notifier.error('Suppression du secteur', err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
