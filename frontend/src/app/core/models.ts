// Mirrors of the backend DTOs (tn.esprit.rh.achat.dto). Dates travel as ISO strings.

export interface Produit {
  idProduit?: number;
  codeProduit: string;
  libelleProduit: string;
  prix: number;
  dateCreation?: string | null;
  dateDerniereModification?: string | null;
  /** #71, read only (set by the assign commands): the produit's stock and categorie in the read model */
  idStock?: number | null;
  libelleStock?: string | null;
  idCategorieProduit?: number | null;
  libelleCategorie?: string | null;
}

export interface Stock {
  idStock?: number;
  libelleStock: string;
  qte: number;
  qteMin: number;
}

export interface CategorieProduit {
  idCategorieProduit?: number;
  codeCategorie: string;
  libelleCategorie: string;
}

export interface SecteurActivite {
  idSecteurActivite?: number;
  codeSecteurActivite: string;
  libelleSecteurActivite: string;
}

export type CategorieFournisseur = 'ORDINAIRE' | 'CONVENTIONNE';

export interface Fournisseur {
  idFournisseur?: number;
  code: string;
  libelle: string;
  categorieFournisseur: CategorieFournisseur;
  email?: string | null;
  adresse?: string | null;
  matricule?: string | null;
}

/** Response: the backend never returns the password. */
export interface Operateur {
  idOperateur?: number;
  nom: string;
  prenom: string;
}

/** Request: password required on creation, optional on update (kept when empty). */
export interface OperateurRequest extends Operateur {
  password?: string | null;
}

/** VALIDEE: priced; EN_ATTENTE: a dependency was down, the job completes it; REJETEE: a reference does not exist */
export type StatutFacture = 'VALIDEE' | 'EN_ATTENTE' | 'REJETEE';

/** Invoice line: produitId, qteCommandee, pourcentageRemise sent; the amounts computed by facture-service */
export interface DetailFacture {
  idDetailFacture?: number;
  produitId: number;
  qteCommandee: number;
  pourcentageRemise?: number | null;
  montantRemise?: number;
  prixTotalDetail?: number;
}

export interface Facture {
  idFacture?: number;
  montantRemise: number;
  montantFacture: number;
  dateCreationFacture?: string | null;
  dateDerniereModificationFacture?: string | null;
  archivee?: boolean | null;
  fournisseurId?: number | null;
  operateurId?: number | null;
  /** null for invoices created before the fallback of Phase 4 (= validated) */
  statut?: StatutFacture | null;
  /** why EN_ATTENTE or REJETEE */
  motifStatut?: string | null;
  detailsFacture?: DetailFacture[];
}

/** #71: what the form sends; facture-service requires the fournisseur and at least one line */
export interface FactureRequest {
  fournisseurId: number;
  detailsFacture: { produitId: number; qteCommandee: number; pourcentageRemise: number }[];
}

export interface Reglement {
  idReglement?: number;
  montantPaye: number;
  montantRestant: number;
  payee?: boolean | null;
  dateReglement?: string | null;
  factureId?: number | null;
}

/** #71: GET /SpringMVC/status (the Gateway): instances registered UP in Eureka, per microservice */
export interface ServiceStatus {
  name: string;
  instances: number;
  ports: number[];
}

export interface GatewayStatus {
  checkedAt: string;
  services: ServiceStatus[];
}
