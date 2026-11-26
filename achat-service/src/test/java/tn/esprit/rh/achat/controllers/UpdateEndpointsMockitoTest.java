package tn.esprit.rh.achat.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.achat.dto.*;
import tn.esprit.rh.achat.entities.*;
import tn.esprit.rh.achat.services.*;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Controller logic of the modify-* endpoints: load the existing entity, copy scalar fields, keep relations. */
@ExtendWith(MockitoExtension.class)
class UpdateEndpointsMockitoTest {

    @Mock
    private IProduitService produitService;
    @Mock
    private IOperateurService operateurService;
    @Mock
    private IFournisseurService fournisseurService;
    @Mock
    private ICategorieProduitService categorieProduitService;
    @Mock
    private ISecteurActiviteService secteurActiviteService;
    @Mock
    private IStockService stockService;

    @InjectMocks
    private ProduitRestController produitController;
    @InjectMocks
    private OperateurController operateurController;
    @InjectMocks
    private FournisseurRestController fournisseurController;
    @InjectMocks
    private CategorieProduitController categorieController;
    @InjectMocks
    private SecteurActiviteController secteurController;
    @InjectMocks
    private StockRestController stockController;

    // ---------------------------------------------------------------
    // Produit
    // ---------------------------------------------------------------

    @Test
    void modifyProduitKeepsStockAndCategorie() {
        Stock stock = new Stock();
        CategorieProduit categorie = new CategorieProduit();
        Produit existing = new Produit();
        existing.setIdProduit(1L);
        existing.setStock(stock);
        existing.setCategorieProduit(categorie);
        when(produitService.retrieveProduit(1L)).thenReturn(existing);
        when(produitService.updateProduit(existing)).thenReturn(existing);

        ProduitDTO result = produitController.modifyProduit(new ProduitDTO(1L, "P1", "Ecran", 300f, null, null));

        verify(produitService).updateProduit(existing);
        assertSame(stock, existing.getStock());
        assertSame(categorie, existing.getCategorieProduit());
        assertEquals("Ecran", result.getLibelleProduit());
    }

    @Test
    void modifyProduitReturns404WhenProduitDoesNotExist() {
        when(produitService.retrieveProduit(42L)).thenReturn(null);
        ProduitDTO dto = new ProduitDTO(42L, "P", "X", 1f, null, null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> produitController.modifyProduit(dto));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
        verify(produitService, never()).updateProduit(any());
    }

    @Test
    void modifyProduitReturns400WhenIdIsMissing() {
        ProduitDTO dto = new ProduitDTO(null, "P", "X", 1f, null, null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> produitController.modifyProduit(dto));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        verifyNoInteractions(produitService);
    }

    @Test
    void addProduitMapsDtoToEntityAndBack() {
        when(produitService.addProduit(any(Produit.class))).thenAnswer(invocation -> {
            Produit p = invocation.getArgument(0);
            p.setIdProduit(3L);
            return p;
        });

        ProduitDTO result = produitController.addProduit(new ProduitDTO(null, "P3", "Cable", 15f, new Date(), null));

        assertEquals(3L, result.getIdProduit());
        assertEquals("P3", result.getCodeProduit());
    }

    // ---------------------------------------------------------------
    // Operateur
    // ---------------------------------------------------------------

    @Test
    void modifyOperateurKeepsFacturesAndPassword() {
        Operateur existing = new Operateur();
        existing.setIdOperateur(2L);
        existing.setPassword("secret");
        existing.setFactures(new HashSet<>(Collections.singleton(new Facture())));
        when(operateurService.retrieveOperateur(2L)).thenReturn(existing);
        when(operateurService.updateOperateur(existing)).thenReturn(existing);

        OperateurDTO result = operateurController.modifyOperateur(new OperateurRequestDTO(2L, "Salhi", "Ahmed", null));

        verify(operateurService).updateOperateur(existing);
        assertEquals(1, existing.getFactures().size());
        assertEquals("secret", existing.getPassword());
        assertEquals("Salhi", result.getNom());
    }

    @Test
    void modifyOperateurReturns404WhenOperateurDoesNotExist() {
        when(operateurService.retrieveOperateur(9L)).thenReturn(null);
        OperateurRequestDTO dto = new OperateurRequestDTO(9L, "N", "P", null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> operateurController.modifyOperateur(dto));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
        verify(operateurService, never()).updateOperateur(any());
    }

    // ---------------------------------------------------------------
    // Fournisseur
    // ---------------------------------------------------------------

    @Test
    void modifyFournisseurKeepsSecteursAndDetailId() {
        DetailFournisseur detail = new DetailFournisseur();
        detail.setIdDetailFournisseur(10L);
        Fournisseur existing = new Fournisseur();
        existing.setIdFournisseur(7L);
        existing.setDetailFournisseur(detail);
        existing.setSecteurActivites(new HashSet<>(Collections.singleton(new SecteurActivite())));
        when(fournisseurService.retrieveFournisseur(7L)).thenReturn(existing);
        when(fournisseurService.updateFournisseur(existing)).thenReturn(existing);

        FournisseurDTO result = fournisseurController.modifyFournisseur(new FournisseurDTO(7L, "F1", "Fournisseur",
                CategorieFournisseur.ORDINAIRE, "new@mail.tn", "Tunis", "M1"));

        verify(fournisseurService).updateFournisseur(existing);
        assertEquals(10L, existing.getDetailFournisseur().getIdDetailFournisseur());
        assertEquals(1, existing.getSecteurActivites().size());
        assertEquals("new@mail.tn", result.getEmail());
    }

    @Test
    void addFournisseurAppliesDetailFieldsToTheCreatedDetail() {
        DetailFournisseur created = new DetailFournisseur();
        created.setDateDebutCollaboration(new Date());
        Fournisseur saved = new Fournisseur();
        saved.setIdFournisseur(11L);
        saved.setDetailFournisseur(created);
        when(fournisseurService.addFournisseur(any(Fournisseur.class))).thenReturn(saved);
        when(fournisseurService.updateFournisseur(saved)).thenReturn(saved);

        FournisseurDTO result = fournisseurController.addFournisseur(new FournisseurDTO(null, "F2", "F",
                CategorieFournisseur.CONVENTIONNE, "contact@f2.tn", "Sousse", "M2"));

        verify(fournisseurService).updateFournisseur(saved);
        assertSame(created, saved.getDetailFournisseur(), "the service-created detail is kept");
        assertEquals("contact@f2.tn", result.getEmail());
        assertEquals("Sousse", result.getAdresse());
    }

    @Test
    void addFournisseurWithoutDetailFieldsSavesOnce() {
        Fournisseur saved = new Fournisseur();
        saved.setIdFournisseur(12L);
        when(fournisseurService.addFournisseur(any(Fournisseur.class))).thenReturn(saved);

        fournisseurController.addFournisseur(new FournisseurDTO(null, "F3", "F", CategorieFournisseur.ORDINAIRE, null, null, null));

        verify(fournisseurService, never()).updateFournisseur(any());
    }

    // ---------------------------------------------------------------
    // CategorieProduit / SecteurActivite / Stock
    // ---------------------------------------------------------------

    @Test
    void modifyCategorieProduitKeepsProduits() {
        CategorieProduit existing = new CategorieProduit();
        existing.setIdCategorieProduit(1L);
        existing.setProduits(new HashSet<>(Collections.singleton(new Produit())));
        when(categorieProduitService.retrieveCategorieProduit(1L)).thenReturn(existing);
        when(categorieProduitService.updateCategorieProduit(existing)).thenReturn(existing);

        CategorieProduitDTO result = categorieController.modifyCategorieProduit(new CategorieProduitDTO(1L, "C", "Info"));

        assertEquals(1, existing.getProduits().size());
        assertEquals("Info", result.getLibelleCategorie());
    }

    @Test
    void modifySecteurActiviteKeepsFournisseurs() {
        SecteurActivite existing = new SecteurActivite();
        existing.setIdSecteurActivite(1L);
        existing.setFournisseurs(new HashSet<>(Collections.singleton(new Fournisseur())));
        when(secteurActiviteService.retrieveSecteurActivite(1L)).thenReturn(existing);
        when(secteurActiviteService.updateSecteurActivite(existing)).thenReturn(existing);

        SecteurActiviteDTO result = secteurController.modifySecteurActivite(new SecteurActiviteDTO(1L, "S", "Industrie"));

        assertEquals(1, existing.getFournisseurs().size());
        assertEquals("Industrie", result.getLibelleSecteurActivite());
    }

    @Test
    void modifyStockKeepsProduits() {
        Stock existing = new Stock();
        existing.setIdStock(1L);
        existing.setProduits(new HashSet<>(Collections.singleton(new Produit())));
        when(stockService.retrieveStock(1L)).thenReturn(existing);
        when(stockService.updateStock(existing)).thenReturn(existing);

        StockDTO result = stockController.modifyStock(new StockDTO(1L, "Depot", 20, 2));

        assertEquals(1, existing.getProduits().size());
        assertEquals(20, result.getQte());
    }

    @Test
    void modifyStockReturns404WhenStockDoesNotExist() {
        when(stockService.retrieveStock(5L)).thenReturn(null);
        StockDTO dto = new StockDTO(5L, "X", 1, 1);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> stockController.modifyStock(dto));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
    }
}
