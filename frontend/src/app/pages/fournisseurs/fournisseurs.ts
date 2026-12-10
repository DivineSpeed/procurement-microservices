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
import { Fournisseur } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { FieldDef } from '../../shared/entity-form-dialog';
import { confirmAction, matches, openForm } from '../../shared/crud';

const FOURNISSEUR_FIELDS: FieldDef[] = [
  { key: 'code', label: 'Code', type: 'text', required: true },
  { key: 'libelle', label: 'Libellé', type: 'text', required: true },
  {
    key: 'categorieFournisseur',
    label: 'Catégorie',
    type: 'select',
    required: true,
    options: [
      { value: 'ORDINAIRE', label: 'Ordinaire' },
      { value: 'CONVENTIONNE', label: 'Conventionné' },
    ],
  },
  { key: 'email', label: 'E-mail', type: 'email' },
  { key: 'adresse', label: 'Adresse', type: 'text' },
  { key: 'matricule', label: 'Matricule fiscal', type: 'text' },
];

@Component({
  selector: 'app-fournisseurs',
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
      <app-page-header icon="local_shipping" title="Fournisseurs" subtitle="CoordonnÃ©es, catÃ©gorie et secteurs d'activitÃ©" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="code, libellé, e-mail" />
        </mat-form-field>
        @if (auth.isAdmin()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouveau fournisseur</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="code">
            <th mat-header-cell *matHeaderCellDef>Code</th>
            <td mat-cell *matCellDef="let f">{{ f.code }}</td>
          </ng-container>
          <ng-container matColumnDef="libelle">
            <th mat-header-cell *matHeaderCellDef>Libellé</th>
            <td mat-cell *matCellDef="let f">{{ f.libelle }}</td>
          </ng-container>
          <ng-container matColumnDef="categorieFournisseur">
            <th mat-header-cell *matHeaderCellDef>Catégorie</th>
            <td mat-cell *matCellDef="let f">
              <span class="badge" [class.ok]="f.categorieFournisseur === 'CONVENTIONNE'">
                {{ f.categorieFournisseur === 'CONVENTIONNE' ? 'Conventionné' : 'Ordinaire' }}
              </span>
            </td>
          </ng-container>
          <ng-container matColumnDef="email">
            <th mat-header-cell *matHeaderCellDef>E-mail</th>
            <td mat-cell *matCellDef="let f">{{ f.email }}</td>
          </ng-container>
          <ng-container matColumnDef="adresse">
            <th mat-header-cell *matHeaderCellDef>Adresse</th>
            <td mat-cell *matCellDef="let f">{{ f.adresse }}</td>
          </ng-container>
          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let f" class="actions-cell">
              @if (auth.isAdmin()) {
                <button mat-icon-button matTooltip="Modifier" (click)="edit(f)"><mat-icon>edit</mat-icon></button>
                <button mat-icon-button matTooltip="Affecter un secteur d'activité" (click)="assignSecteur(f)">
                  <mat-icon>business</mat-icon>
                </button>
                <button mat-icon-button matTooltip="Supprimer" (click)="remove(f)"><mat-icon>delete</mat-icon></button>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>local_shipping</mat-icon><p>Aucun fournisseur</p></div>
        }
      </div>
    </div>
  `,
})
export class Fournisseurs {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['code', 'libelle', 'categorieFournisseur', 'email', 'adresse', 'actions'];
  protected readonly rows = signal<Fournisseur[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((f) => matches(this.filter(), f.code, f.libelle, f.email)),
  );

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .fournisseurs()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.rows.set(rows),
        error: (err) => this.notifier.error('Chargement des fournisseurs', err),
      });
  }

  add(): void {
    openForm(this.dialog, {
      title: 'Nouveau fournisseur',
      fields: FOURNISSEUR_FIELDS,
      value: { categorieFournisseur: 'ORDINAIRE' },
    })
      .pipe(switchMap((value) => this.api.addFournisseur(value as unknown as Fournisseur)))
      .subscribe({
        next: () => this.done('Fournisseur ajouté'),
        error: (err) => this.notifier.error('Ajout du fournisseur', err),
      });
  }

  edit(f: Fournisseur): void {
    openForm(this.dialog, { title: `Modifier ${f.code}`, fields: FOURNISSEUR_FIELDS, value: { ...f } })
      .pipe(switchMap((value) => this.api.updateFournisseur({ ...(value as unknown as Fournisseur), idFournisseur: f.idFournisseur })))
      .subscribe({
        next: () => this.done('Fournisseur modifié'),
        error: (err) => this.notifier.error('Modification du fournisseur', err),
      });
  }

  assignSecteur(f: Fournisseur): void {
    this.api
      .secteurs()
      .pipe(
        switchMap((secteurs) =>
          openForm(this.dialog, {
            title: `Affecter un secteur à ${f.code}`,
            submitLabel: 'Affecter',
            fields: [
              {
                key: 'idSecteurActivite',
                label: "Secteur d'activité",
                type: 'select',
                required: true,
                options: secteurs.map((s) => ({ value: s.idSecteurActivite, label: `${s.codeSecteurActivite} — ${s.libelleSecteurActivite}` })),
                hint: secteurs.length ? undefined : "Aucun secteur : créez-en un dans l'écran Secteurs d'activité",
              },
            ],
          }),
        ),
        switchMap((value) => this.api.assignSecteurToFournisseur(value['idSecteurActivite'] as number, f.idFournisseur!)),
      )
      .subscribe({
        next: () => this.done(`Secteur affecté à ${f.code}`),
        error: (err) => this.notifier.error('Affectation du secteur', err),
      });
  }

  remove(f: Fournisseur): void {
    confirmAction(this.dialog, { title: 'Supprimer le fournisseur', message: `Supprimer ${f.code} — ${f.libelle} ?` })
      .pipe(switchMap(() => this.api.deleteFournisseur(f.idFournisseur!)))
      .subscribe({
        next: () => this.done('Fournisseur supprimé'),
        error: (err) => this.notifier.error('Suppression du fournisseur', err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
