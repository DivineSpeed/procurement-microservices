package tn.esprit.rh.produit.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.ProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Edge cases of the produit-service services (from the monolith's ServiceEdgeCasesMockitoTest). */
@ExtendWith(MockitoExtension.class)
class ProduitServiceEdgeCasesMockitoTest {

    @Mock
    private ProduitRepository produitRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private CategorieProduitRepository categorieProduitRepository;

    @InjectMocks
    private ProduitServiceImpl produitService;
    @InjectMocks
    private StockServiceImpl stockService;

    @Test
    void assignProduitToStockFailsWhenProduitDoesNotExist() {
        when(produitRepository.findById(1L)).thenReturn(Optional.empty());
        when(stockRepository.findById(2L)).thenReturn(Optional.of(new Stock()));

        assertThrows(NullPointerException.class, () -> produitService.assignProduitToStock(1L, 2L));
        verify(produitRepository, never()).save(any());
    }

    @Test
    void assignProduitToMissingStockDetachesTheProduit() {
        Produit produit = new Produit();
        produit.setStock(new Stock());
        when(produitRepository.findById(1L)).thenReturn(Optional.of(produit));
        when(stockRepository.findById(2L)).thenReturn(Optional.empty());

        produitService.assignProduitToStock(1L, 2L);

        assertNull(produit.getStock());
        verify(produitRepository).save(produit);
    }

    @Test
    void addStockReturnsNullWhenRepositoryReturnsNull() {
        Stock stock = new Stock();
        stock.setLibelleStock("Depot");

        assertNull(stockService.addStock(stock));
        verify(stockRepository).save(stock);
    }

    @Test
    void addProduitSetsBothDates() {
        Produit produit = new Produit();

        produitService.addProduit(produit);

        assertNotNull(produit.getDateCreation());
        assertEquals(produit.getDateCreation(), produit.getDateDerniereModification());
    }
}
