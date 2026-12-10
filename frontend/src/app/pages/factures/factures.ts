import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { MatDialog } from '@angular/material/dialog';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { filter, finalize, forkJoin, switchMap } from 'rxjs';
import { AchatApi } from '../../core/achat-api';
import { Auth } from '../../core/auth';
import { Facture, FactureRequest, Fournisseur, Produit } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { PageHeader } from '../../shared/page-header';
import { confirmAction, matches, openForm } from '../../shared/crud';
import { FactureFormData, FactureFormDialog } from './facture-form-dialog';
import { FactureDetailsData, FactureDetailsDialog } from './facture-details-dialog';
import { statutBadge } from './facture-statut';

/** While an invoice is EN_ATTENTE, the list is reloaded every 10 s: facture-service's job validates it within ~30 s */
const PENDING_REFRESH_MS = 10000;

@Component({
  selector: 'app-factures',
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
      <app-page-header icon="receipt_long" title="Factures" subtitle="Factures fournisseurs : lignes valorisées par produit-service, statut, opérateurs" [count]="rows().length">
        <mat-form-field class="filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput (input)="filter.set($any($event.target).value)" placeholder="n°, fournisseur, statut" />
        </mat-form-field>
        @if (auth.canCreateFacturesAndReglements()) {
          <button mat-flat-button (click)="add()"><mat-icon>add</mat-icon> Nouvelle facture</button>
        }
      </app-page-header>

      <div class="table-wrap">
        @if (loading()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <table mat-table [dataSource]="filtered()">
          <ng-container matColumnDef="idFacture">
            <th mat-header-cell *matHeaderCellDef>N°</th>
            <td mat-cell *matCellDef="let f">#{{ f.idFacture }}</td>
          </ng-container>
          <ng-container matColumnDef="fournisseur">
            <th mat-header-cell *matHeaderCellDef>Fournisseur</th>
            <td mat-cell *matCellDef="let f">{{ fournisseurLabel(f) }}</td>
          </ng-container>
          <ng-container matColumnDef="montantFacture">
            <th mat-header-cell *matHeaderCellDef>Montant</th>
            <td mat-cell *matCellDef="let f">{{ f.montantFacture | number: '1.3-3' }} DT</td>
          </ng-container>
          <ng-container matColumnDef="montantRemise">
            <th mat-header-cell *matHeaderCellDef>Remise</th>
            <td mat-cell *matCellDef="let f">{{ f.montantRemise | number: '1.3-3' }} DT</td>
          </ng-container>
          <ng-container matColumnDef="dateCreationFacture">
            <th mat-header-cell *matHeaderCellDef>Date</th>
            <td mat-cell *matCellDef="let f">{{ f.dateCreationFacture | date: 'dd/MM/yyyy' }}</td>
          </ng-container>
          <ng-container matColumnDef="statut">
            <th mat-header-cell *matHeaderCellDef>Statut</th>
            <td mat-cell *matCellDef="let f">
              <span class="badge" [class]="badge(f).css" [matTooltip]="f.motifStatut ?? ''">{{ badge(f).label }}</span>
            </td>
          </ng-container>
          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let f" class="actions-cell">
              <button mat-icon-button matTooltip="Détails et lignes" (click)="details(f)"><mat-icon>visibility</mat-icon></button>
              @if (auth.isAdmin()) {
                <button mat-icon-button matTooltip="Affecter un opérateur" (click)="assignOperateur(f)">
                  <mat-icon>person_add</mat-icon>
                </button>
                <button mat-icon-button matTooltip="Annuler la facture" [disabled]="f.archivee" (click)="cancel(f)">
                  <mat-icon>block</mat-icon>
                </button>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
        @if (!loading() && filtered().length === 0) {
          <div class="empty"><mat-icon>receipt_long</mat-icon><p>Aucune facture</p></div>
        }
      </div>
    </div>
  `,
})
export class Factures {
  private readonly api = inject(AchatApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  protected readonly auth = inject(Auth);

  protected readonly columns = ['idFacture', 'fournisseur', 'montantFacture', 'montantRemise', 'dateCreationFacture', 'statut', 'actions'];
  protected readonly rows = signal<Facture[]>([]);
  protected readonly fournisseurs = signal<Fournisseur[]>([]);
  protected readonly loading = signal(false);
  protected readonly filter = signal('');
  protected readonly filtered = computed(() =>
    this.rows().filter((f) =>
      matches(this.filter(), `#${f.idFacture}`, f.idFacture, f.montantFacture, this.fournisseurLabel(f), statutBadge(f).label),
    ),
  );
  protected readonly badge = statutBadge;
  private refreshTimer: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.refreshTimer));
    this.api.fournisseurs().subscribe({ next: (list) => this.fournisseurs.set(list), error: () => undefined });
    this.load();
  }

  load(quiet = false): void {
    clearTimeout(this.refreshTimer);
    if (!quiet) {
      this.loading.set(true);
    }
    this.api
      .factures()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => {
          this.rows.set(rows);
          if (rows.some((f) => f.statut === 'EN_ATTENTE' && !f.archivee)) {
            this.refreshTimer = setTimeout(() => this.load(true), PENDING_REFRESH_MS);
          }
        },
        error: (err) => this.notifier.error('Chargement des factures', err),
      });
  }

  protected fournisseurLabel(f: Facture): string {
    if (f.fournisseurId == null) {
      return '—';
    }
    const fournisseur = this.fournisseurs().find((x) => x.idFournisseur === f.fournisseurId);
    return fournisseur ? fournisseur.libelle : `#${f.fournisseurId}`;
  }

  /** #71: fournisseur + lines; facture-service prices them (Feign) and answers 200 VALIDEE or 202 EN_ATTENTE */
  add(): void {
    forkJoin({ fournisseurs: this.api.fournisseurs(), produits: this.api.produits() })
      .pipe(
        switchMap((data) =>
          this.dialog
            .open<FactureFormDialog, FactureFormData, FactureRequest>(FactureFormDialog, { data, autoFocus: 'first-tabbable' })
            .afterClosed(),
        ),
        filter((request): request is FactureRequest => !!request),
        switchMap((request) => this.api.addFacture(request)),
      )
      .subscribe({
        next: (response) => {
          const f = response.body;
          if (response.status === 202) {
            this.notifier.success(`Facture #${f?.idFacture} enregistrée EN ATTENTE : ${f?.motifStatut ?? 'un service est indisponible'}`);
          } else {
            this.notifier.success(`Facture #${f?.idFacture} validée : ${f?.montantFacture?.toFixed(3)} DT`);
          }
          this.load();
        },
        error: (err) => this.notifier.error('Création de la facture', err),
      });
  }

  /** #71: the invoice as stored, with its priced lines */
  details(f: Facture): void {
    forkJoin({ facture: this.api.retrieveFacture(f.idFacture!), produits: this.api.produits() }).subscribe({
      next: ({ facture, produits }) =>
        this.dialog.open<FactureDetailsDialog, FactureDetailsData>(FactureDetailsDialog, {
          data: {
            facture,
            produits,
            fournisseur: this.fournisseurs().find((x) => x.idFournisseur === facture.fournisseurId),
          },
        }),
      error: (err) => this.notifier.error('Détails de la facture', err),
    });
  }

  /** The backend archives the facture (archivee = true): it stays visible as "Annulée". */
  cancel(f: Facture): void {
    confirmAction(this.dialog, {
      title: 'Annuler la facture',
      message: `Annuler la facture #${f.idFacture} ? Elle restera visible avec le statut « Annulée ».`,
      confirmLabel: 'Annuler la facture',
    })
      .pipe(switchMap(() => this.api.cancelFacture(f.idFacture!)))
      .subscribe({
        next: () => this.done(`Facture #${f.idFacture} annulée`),
        error: (err) => this.notifier.error('Annulation de la facture', err),
      });
  }

  assignOperateur(f: Facture): void {
    this.api
      .operateurs()
      .pipe(
        switchMap((operateurs) =>
          openForm(this.dialog, {
            title: `Affecter un opérateur à la facture #${f.idFacture}`,
            submitLabel: 'Affecter',
            fields: [
              {
                key: 'idOperateur',
                label: 'Opérateur',
                type: 'select',
                required: true,
                options: operateurs.map((o) => ({ value: o.idOperateur, label: `${o.prenom} ${o.nom}` })),
                hint: operateurs.length ? undefined : "Aucun opérateur : créez-en un dans l'écran Opérateurs",
              },
            ],
          }),
        ),
        switchMap((value) => this.api.assignOperateurToFacture(value['idOperateur'] as number, f.idFacture!)),
      )
      .subscribe({
        next: () => this.done(`Opérateur affecté à la facture #${f.idFacture}`),
        error: (err) => this.notifier.error("Affectation de l'opérateur", err),
      });
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.load();
  }
}
