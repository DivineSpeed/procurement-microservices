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

import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProduitServiceImplMockitoTest {

    @Mock
    private ProduitRepository produitRepository;

    @Mock
    private StockRepository stockRepository;

    @Mock
    private CategorieProduitRepository categorieProduitRepository;

    @InjectMocks
    private ProduitServiceImpl produitService;

    // ---------------------------------------------------------------
    // retrieveAllProduits
    // ---------------------------------------------------------------

    @Test
    void retrieveAllProduitsReturnsRepositoryResults() {
        List<Produit> produits = Arrays.asList(new Produit(), new Produit());
        when(produitRepository.findAll()).thenReturn(produits);

        assertEquals(produits, produitService.retrieveAllProduits());
        verify(produitRepository).findAll();
    }

    // ---------------------------------------------------------------
    // addProduit
    // ---------------------------------------------------------------

    @Test
    void addProduitSavesAndReturnsProduit() {
        Produit produit = new Produit();
        produit.setCodeProduit("P001");
        produit.setLibelleProduit("Ordinateur portable");
        produit.setPrix(2500f);
        when(produitRepository.save(produit)).thenReturn(produit);

        assertSame(produit, produitService.addProduit(produit));
        verify(produitRepository).save(produit);
    }

    // ---------------------------------------------------------------
    // deleteProduit
    // ---------------------------------------------------------------

    @Test
    void deleteProduitDeletesById() {
        Long id = 1L;

        produitService.deleteProduit(id);

        verify(produitRepository).deleteById(id);
    }

    // ---------------------------------------------------------------
    // updateProduit
    // ---------------------------------------------------------------

    @Test
    void updateProduitSavesAndReturnsProduit() {
        Produit produit = new Produit();
        produit.setCodeProduit("P002");
        produit.setLibelleProduit("Clavier mécanique");
        produit.setPrix(150f);
        when(produitRepository.save(produit)).thenReturn(produit);

        assertSame(produit, produitService.updateProduit(produit));
        verify(produitRepository).save(produit);
    }

    // ---------------------------------------------------------------
    // retrieveProduit
    // ---------------------------------------------------------------

    @Test
    void retrieveProduitReturnsFoundProduit() {
        Long id = 1L;
        Produit produit = new Produit();
        produit.setCodeProduit("P003");
        produit.setLibelleProduit("Écran 27 pouces");
        when(produitRepository.findById(id)).thenReturn(Optional.of(produit));

        assertSame(produit, produitService.retrieveProduit(id));
        verify(produitRepository).findById(id);
    }

    @Test
    void retrieveProduitReturnsNullWhenProduitDoesNotExist() {
        Long id = 99L;
        when(produitRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(produitService.retrieveProduit(id));
        verify(produitRepository).findById(id);
    }

    // ---------------------------------------------------------------
    // assignProduitToStock
    // ---------------------------------------------------------------

    @Test
    void assignProduitToStockLinksProductToStock() {
        Long idProduit = 1L;
        Long idStock = 2L;

        Produit produit = new Produit();
        produit.setCodeProduit("P004");
        Stock stock = new Stock("Matières premières", 100, 10);

        when(produitRepository.findById(idProduit)).thenReturn(Optional.of(produit));
        when(stockRepository.findById(idStock)).thenReturn(Optional.of(stock));
        when(produitRepository.save(produit)).thenReturn(produit);

        produitService.assignProduitToStock(idProduit, idStock);

        assertSame(stock, produit.getStock());
        verify(produitRepository).findById(idProduit);
        verify(stockRepository).findById(idStock);
        verify(produitRepository).save(produit);
    }
}
