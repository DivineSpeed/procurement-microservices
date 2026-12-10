import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AchatApi } from './achat-api';
import { Produit } from './models';

describe('AchatApi', () => {
  let api: AchatApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AchatApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lists produits from the Spring Boot context path', () => {
    const rows: Produit[] = [{ idProduit: 1, codeProduit: 'P1', libelleProduit: 'Ecran', prix: 300 }];
    let received: Produit[] = [];
    api.produits().subscribe((r) => (received = r));

    const req = http.expectOne('/SpringMVC/produit/retrieve-all-produits');
    expect(req.request.method).toBe('GET');
    req.flush(rows);
    expect(received).toEqual(rows);
  });

  it('creates, updates and deletes a produit with the right verbs', () => {
    const p: Produit = { idProduit: 7, codeProduit: 'P7', libelleProduit: 'Clavier', prix: 80 };

    api.addProduit(p).subscribe();
    const add = http.expectOne('/SpringMVC/produit/add-produit');
    expect(add.request.method).toBe('POST');
    expect(add.request.body).toEqual(p);
    add.flush(p);

    api.updateProduit(p).subscribe();
    const update = http.expectOne('/SpringMVC/produit/modify-produit');
    expect(update.request.method).toBe('PUT');
    update.flush(p);

    api.deleteProduit(7).subscribe();
    const del = http.expectOne('/SpringMVC/produit/remove-produit/7');
    expect(del.request.method).toBe('DELETE');
    del.flush(null);
  });

  it('assigns a produit to a stock with ids in the path', () => {
    api.assignProduitToStock(3, 5).subscribe();
    const req = http.expectOne('/SpringMVC/produit/assignProduitToStock/3/5');
    expect(req.request.method).toBe('PUT');
    req.flush(null);
  });

  it('sends date ranges as path segments for the indicators', () => {
    api.chiffreAffaire('2026-01-01', '2026-12-31').subscribe();
    http.expectOne('/SpringMVC/reglement/getChiffreAffaireEntreDeuxDate/2026-01-01/2026-12-31').flush(1200);

    api.pourcentageRecouvrement('2026-01-01', '2026-12-31').subscribe();
    http.expectOne('/SpringMVC/facture/pourcentageRecouvrement/2026-01-01/2026-12-31').flush(75);
  });

  it('assigns a produit to a categorie (#71, CQRS command of Phase 7)', () => {
    api.assignProduitToCategorie(7, 3).subscribe();
    const req = http.expectOne('/SpringMVC/produit/assignProduitToCategorie/7/3');
    expect(req.request.method).toBe('PUT');
    req.flush({ idProduit: 7, codeProduit: 'P7', libelleProduit: 'Clavier', prix: 80, libelleCategorie: 'Informatique' });
  });

  it('creates a facture and keeps the HTTP status (#71: 202 = EN_ATTENTE)', () => {
    let status = 0;
    const body = { fournisseurId: 4, detailsFacture: [{ produitId: 1, qteCommandee: 2, pourcentageRemise: 0 }] };
    api.addFacture(body).subscribe((response) => (status = response.status));
    const req = http.expectOne('/SpringMVC/facture/add-facture');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush({ idFacture: 12, statut: 'EN_ATTENTE', montantFacture: 0, montantRemise: 0 }, { status: 202, statusText: 'Accepted' });
    expect(status).toBe(202);
  });

  it('reads one facture and the services status (#71)', () => {
    api.retrieveFacture(12).subscribe();
    http.expectOne('/SpringMVC/facture/retrieve-facture/12').flush({ idFacture: 12, montantFacture: 0, montantRemise: 0 });

    api.status().subscribe();
    http.expectOne('/SpringMVC/status').flush({ checkedAt: '2026-12-10T10:00:00Z', services: [] });
  });
});
