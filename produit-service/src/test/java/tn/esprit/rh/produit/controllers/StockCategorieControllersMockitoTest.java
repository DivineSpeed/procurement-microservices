package tn.esprit.rh.produit.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.produit.dto.CategorieProduitDTO;
import tn.esprit.rh.produit.dto.StockDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.services.ICategorieProduitService;
import tn.esprit.rh.produit.services.IStockService;

import java.util.Collections;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Controller logic of the stock and categorie endpoints (classic CRUD; from the monolith's UpdateEndpointsMockitoTest).
 * The produit endpoints became CQRS in #61: see the tests of the cqrs package.
 */
@ExtendWith(MockitoExtension.class)
class StockCategorieControllersMockitoTest {

    @Mock
    private ICategorieProduitService categorieProduitService;
    @Mock
    private IStockService stockService;

    @InjectMocks
    private CategorieProduitController categorieController;
    @InjectMocks
    private StockRestController stockController;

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
