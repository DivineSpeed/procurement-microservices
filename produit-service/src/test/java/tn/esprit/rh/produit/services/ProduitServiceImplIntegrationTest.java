package tn.esprit.rh.produit.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(ProduitServiceImpl.class)
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ProduitServiceImplIntegrationTest {

    @Autowired
    private IProduitService produitService;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private tn.esprit.rh.produit.repositories.ProduitRepository produitRepository;

    @BeforeEach
    void cleanDatabase() {
        produitRepository.deleteAll();
        stockRepository.deleteAll();
    }

    // ---------------------------------------------------------------
    // Helper
    // ---------------------------------------------------------------

    /** Creates a Produit with the given fields (not yet persisted). */
    private Produit buildProduit(String code, String libelle, float prix) {
        Produit p = new Produit();
        p.setCodeProduit(code);
        p.setLibelleProduit(libelle);
        p.setPrix(prix);
        p.setDateCreation(new Date());
        p.setDateDerniereModification(new Date());
        return p;
    }

    // ---------------------------------------------------------------
    // add + retrieve
    // ---------------------------------------------------------------

    @Test
    void addAndRetrieveProduitUsesDatabase() {
        Produit saved = produitService.addProduit(buildProduit("P001", "Ordinateur portable", 2500f));

        assertNotNull(saved.getIdProduit());
        Produit retrieved = produitService.retrieveProduit(saved.getIdProduit());
        assertEquals("P001", retrieved.getCodeProduit());
        assertEquals("Ordinateur portable", retrieved.getLibelleProduit());
        assertEquals(2500f, retrieved.getPrix(), 0.01f);
    }

    // ---------------------------------------------------------------
    // retrieveAllProduits
    // ---------------------------------------------------------------

    @Test
    void retrieveAllProduitsReturnsPersistedProduits() {
        produitService.addProduit(buildProduit("P001", "Clavier", 80f));
        produitService.addProduit(buildProduit("P002", "Souris", 40f));

        List<Produit> produits = produitService.retrieveAllProduits();

        assertEquals(2, produits.size());
    }

    // ---------------------------------------------------------------
    // update + delete
    // ---------------------------------------------------------------

    @Test
    void updateAndDeleteProduitUseDatabase() {
        Produit produit = produitService.addProduit(buildProduit("P003", "Écran", 300f));
        produit.setLibelleProduit("Écran 27 pouces");
        produitService.updateProduit(produit);

        assertEquals("Écran 27 pouces",
                produitService.retrieveProduit(produit.getIdProduit()).getLibelleProduit());

        produitService.deleteProduit(produit.getIdProduit());

        assertNull(produitService.retrieveProduit(produit.getIdProduit()));
    }

    // ---------------------------------------------------------------
    // retrieveProduit — not found
    // ---------------------------------------------------------------

    @Test
    void retrieveProduitReturnsNullWhenNotFound() {
        assertNull(produitService.retrieveProduit(999L));
    }

    // ---------------------------------------------------------------
    // assignProduitToStock
    // ---------------------------------------------------------------

    @Test
    void assignProduitToStockLinksProductToStockInDatabase() {
        Produit produit = produitService.addProduit(buildProduit("P004", "Câble HDMI", 15f));
        Stock stock = new Stock("Accessoires informatiques", 200, 20);
        stock = stockRepository.save(stock);

        produitService.assignProduitToStock(produit.getIdProduit(), stock.getIdStock());

        Produit retrieved = produitService.retrieveProduit(produit.getIdProduit());
        assertNotNull(retrieved.getStock());
        assertEquals(stock.getIdStock(), retrieved.getStock().getIdStock());
    }
}
