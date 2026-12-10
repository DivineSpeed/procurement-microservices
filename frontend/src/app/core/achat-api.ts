import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CategorieProduit,
  Facture,
  FactureRequest,
  Fournisseur,
  GatewayStatus,
  Operateur,
  OperateurRequest,
  Produit,
  Reglement,
  SecteurActivite,
  Stock,
} from './models';

/** Base path of the Spring Boot API (context path). Relative: same origin as the frontend. */
export const API = '/SpringMVC';

/** One method per backend endpoint (see the controllers in tn.esprit.rh.achat.controllers). */
@Injectable({ providedIn: 'root' })
export class AchatApi {
  private readonly http = inject(HttpClient);

  // ---- Produits ------------------------------------------------------------------
  produits(): Observable<Produit[]> {
    return this.http.get<Produit[]>(`${API}/produit/retrieve-all-produits`);
  }
  addProduit(p: Produit): Observable<Produit> {
    return this.http.post<Produit>(`${API}/produit/add-produit`, p);
  }
  updateProduit(p: Produit): Observable<Produit> {
    return this.http.put<Produit>(`${API}/produit/modify-produit`, p);
  }
  deleteProduit(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/produit/remove-produit/${id}`);
  }
  assignProduitToStock(idProduit: number, idStock: number): Observable<void> {
    return this.http.put<void>(`${API}/produit/assignProduitToStock/${idProduit}/${idStock}`, null);
  }
  /** #71 (endpoint of Phase 7, CQRS command): 200 without a body once projected (202 if the projection is late) */
  assignProduitToCategorie(idProduit: number, idCategorie: number): Observable<void> {
    return this.http.put<void>(`${API}/produit/assignProduitToCategorie/${idProduit}/${idCategorie}`, null);
  }

  // ---- Stocks --------------------------------------------------------------------
  stocks(): Observable<Stock[]> {
    return this.http.get<Stock[]>(`${API}/stock/retrieve-all-stocks`);
  }
  addStock(s: Stock): Observable<Stock> {
    return this.http.post<Stock>(`${API}/stock/add-stock`, s);
  }
  updateStock(s: Stock): Observable<Stock> {
    return this.http.put<Stock>(`${API}/stock/modify-stock`, s);
  }
  deleteStock(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/stock/remove-stock/${id}`);
  }

  // ---- Catégories de produits ----------------------------------------------------
  categories(): Observable<CategorieProduit[]> {
    return this.http.get<CategorieProduit[]>(`${API}/categorieProduit/retrieve-all-categorieProduit`);
  }
  addCategorie(c: CategorieProduit): Observable<CategorieProduit> {
    return this.http.post<CategorieProduit>(`${API}/categorieProduit/add-categorieProduit`, c);
  }
  updateCategorie(c: CategorieProduit): Observable<CategorieProduit> {
    return this.http.put<CategorieProduit>(`${API}/categorieProduit/modify-categorieProduit`, c);
  }
  deleteCategorie(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/categorieProduit/remove-categorieProduit/${id}`);
  }

  // ---- Secteurs d'activité -------------------------------------------------------
  secteurs(): Observable<SecteurActivite[]> {
    return this.http.get<SecteurActivite[]>(`${API}/secteurActivite/retrieve-all-secteurActivite`);
  }
  addSecteur(s: SecteurActivite): Observable<SecteurActivite> {
    return this.http.post<SecteurActivite>(`${API}/secteurActivite/add-secteurActivite`, s);
  }
  updateSecteur(s: SecteurActivite): Observable<SecteurActivite> {
    return this.http.put<SecteurActivite>(`${API}/secteurActivite/modify-secteurActivite`, s);
  }
  deleteSecteur(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/secteurActivite/remove-secteurActivite/${id}`);
  }

  // ---- Fournisseurs --------------------------------------------------------------
  fournisseurs(): Observable<Fournisseur[]> {
    return this.http.get<Fournisseur[]>(`${API}/fournisseur/retrieve-all-fournisseurs`);
  }
  addFournisseur(f: Fournisseur): Observable<Fournisseur> {
    return this.http.post<Fournisseur>(`${API}/fournisseur/add-fournisseur`, f);
  }
  updateFournisseur(f: Fournisseur): Observable<Fournisseur> {
    return this.http.put<Fournisseur>(`${API}/fournisseur/modify-fournisseur`, f);
  }
  deleteFournisseur(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/fournisseur/remove-fournisseur/${id}`);
  }
  assignSecteurToFournisseur(idSecteur: number, idFournisseur: number): Observable<void> {
    return this.http.put<void>(`${API}/fournisseur/assignSecteurActiviteToFournisseur/${idSecteur}/${idFournisseur}`, null);
  }

  // ---- Opérateurs ----------------------------------------------------------------
  operateurs(): Observable<Operateur[]> {
    return this.http.get<Operateur[]>(`${API}/operateur/retrieve-all-operateurs`);
  }
  addOperateur(o: OperateurRequest): Observable<Operateur> {
    return this.http.post<Operateur>(`${API}/operateur/add-operateur`, o);
  }
  updateOperateur(o: OperateurRequest): Observable<Operateur> {
    return this.http.put<Operateur>(`${API}/operateur/modify-operateur`, o);
  }
  deleteOperateur(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/operateur/remove-operateur/${id}`);
  }

  // ---- Factures ------------------------------------------------------------------
  factures(): Observable<Facture[]> {
    return this.http.get<Facture[]>(`${API}/facture/retrieve-all-factures`);
  }
  retrieveFacture(id: number): Observable<Facture> {
    return this.http.get<Facture>(`${API}/facture/retrieve-facture/${id}`);
  }
  /**
   * #71: the whole response, for its status: 200 = priced and VALIDEE, 202 = accepted EN_ATTENTE (a dependency is
   * down; facture-service's job completes it within ~30 s of its return).
   */
  addFacture(f: FactureRequest): Observable<HttpResponse<Facture>> {
    return this.http.post<Facture>(`${API}/facture/add-facture`, f, { observe: 'response' });
  }
  cancelFacture(id: number): Observable<void> {
    return this.http.put<void>(`${API}/facture/cancel-facture/${id}`, null);
  }
  assignOperateurToFacture(idOperateur: number, idFacture: number): Observable<void> {
    return this.http.put<void>(`${API}/facture/assignOperateurToFacture/${idOperateur}/${idFacture}`, null);
  }
  /** Dates as yyyy-MM-dd. */
  pourcentageRecouvrement(start: string, end: string): Observable<number> {
    return this.http.get<number>(`${API}/facture/pourcentageRecouvrement/${start}/${end}`);
  }

  // ---- Règlements ----------------------------------------------------------------
  reglements(): Observable<Reglement[]> {
    return this.http.get<Reglement[]>(`${API}/reglement/retrieve-all-reglements`);
  }
  addReglement(r: Reglement): Observable<Reglement> {
    return this.http.post<Reglement>(`${API}/reglement/add-reglement`, r);
  }
  /** Dates as yyyy-MM-dd. */
  chiffreAffaire(start: string, end: string): Observable<number> {
    return this.http.get<number>(`${API}/reglement/getChiffreAffaireEntreDeuxDate/${start}/${end}`);
  }

  // ---- Statut des microservices (Gateway, #71) -------------------------------------
  status(): Observable<GatewayStatus> {
    return this.http.get<GatewayStatus>(`${API}/status`);
  }
}
