package tn.esprit.rh.produit.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.produit.dto.CategorieProduitDTO;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.dto.StockDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.services.ICategorieProduitService;
import tn.esprit.rh.produit.services.IProduitService;
import tn.esprit.rh.produit.services.IStockService;

import java.util.Collections;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Controller logic of the produit-service endpoints (from the monolith's UpdateEndpointsMockitoTest). */
@ExtendWith(MockitoExtension.class)
class ProduitControllersMockitoTest {

    @Mock
    private IProduitService produitService;
    @Mock
    private ICategorieProduitService categorieProduitService;
    @Mock
    private IStockService stockService;

    @InjectMocks
    private ProduitRestController produitController;
    @InjectMocks
    private CategorieProduitController categorieController;
    @InjectMocks
    private StockRestController stockController;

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
    void retrieveProduitReturns404WhenItDoesNotExist() {
        when(produitService.retrieveProduit(99L)).thenReturn(null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> produitController.retrieveProduit(99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode(), "facture-service (Feign) relies on this 404");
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

        ProduitDTO result = produitController.addProduit(new ProduitDTO(null, "P3", "Cable", 15f, null, null));

        assertEquals(3L, result.getIdProduit());
        assertEquals("P3", result.getCodeProduit());
    }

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
