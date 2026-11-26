package tn.esprit.rh.produit.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.ProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;
import tn.esprit.rh.produit.services.ProduitServiceImpl;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Database-level proof (H2) that create/modify keep the relations and that the dates are managed by the server
 * (from the monolith's UpdatePathIntegrationTest).
 */
@DataJpaTest
@Import({ProduitServiceImpl.class, ProduitRestController.class})
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ProduitUpdatePathIntegrationTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private ProduitRestController produitController;
    @Autowired
    private ProduitRepository produitRepository;
    @Autowired
    private StockRepository stockRepository;
    @Autowired
    private CategorieProduitRepository categorieProduitRepository;

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    @Test
    void modifyProduitKeepsStockCategorieAndCreationDateInDatabase() {
        Stock stock = new Stock();
        stock.setLibelleStock("Depot central");
        stock.setQte(100);
        stock.setQteMin(10);
        stock = stockRepository.save(stock);
        CategorieProduit categorie = new CategorieProduit();
        categorie.setCodeCategorie("C1");
        categorie.setLibelleCategorie("Informatique");
        categorie = categorieProduitRepository.save(categorie);
        ProduitDTO created = produitController.addProduit(new ProduitDTO(null, "P1", "Ecran", 300f, null, null));
        Produit produit = produitRepository.findById(created.getIdProduit()).orElseThrow(AssertionError::new);
        produit.setStock(stock);
        produit.setCategorieProduit(categorie);
        produitRepository.save(produit);
        flushAndClear();

        produitController.modifyProduit(new ProduitDTO(created.getIdProduit(), "P1", "Ecran 27 pouces", 350f, null, null));
        flushAndClear();

        Produit reloaded = produitRepository.findById(created.getIdProduit()).orElseThrow(AssertionError::new);
        assertEquals("Ecran 27 pouces", reloaded.getLibelleProduit());
        assertEquals(350f, reloaded.getPrix(), 0.01f);
        assertEquals(stock.getIdStock(), reloaded.getStock().getIdStock(), "stock link must survive the update");
        assertEquals(categorie.getIdCategorieProduit(), reloaded.getCategorieProduit().getIdCategorieProduit(),
                "categorie link must survive the update");
        assertNotNull(reloaded.getDateCreation(), "dateCreation set by the server on create, kept on modify");
        assertNotNull(reloaded.getDateDerniereModification());
    }

    @Test
    void addProduitSetsTheCreationDate() {
        ProduitDTO created = produitController.addProduit(new ProduitDTO(null, "P2", "Souris", 20f, null, null));

        assertNotNull(created.getDateCreation(), "the monolith left it empty; now set by the service");
    }
}
