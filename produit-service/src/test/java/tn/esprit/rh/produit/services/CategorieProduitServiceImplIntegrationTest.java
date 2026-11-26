package tn.esprit.rh.produit.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.produit.entities.CategorieProduit;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@DataJpaTest
@Import(CategorieProduitServiceImpl.class)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class CategorieProduitServiceImplIntegrationTest {

    @Autowired
    private ICategorieProduitService categorieProduitService;

    @BeforeEach
    void cleanDatabase() {
        categorieProduitService.retrieveAllCategorieProduits().forEach(categorie ->
                categorieProduitService.deleteCategorieProduit(categorie.getIdCategorieProduit()));
    }

    private CategorieProduit newCategorie(String code, String libelle) {
        CategorieProduit categorie = new CategorieProduit();
        categorie.setCodeCategorie(code);
        categorie.setLibelleCategorie(libelle);
        return categorie;
    }

    @Test
    void addAndRetrieveCategorieProduitUsesDatabase() {
        CategorieProduit saved = categorieProduitService.addCategorieProduit(newCategorie("CAT1", "Informatique"));

        assertNotNull(saved.getIdCategorieProduit());
        CategorieProduit retrieved = categorieProduitService.retrieveCategorieProduit(saved.getIdCategorieProduit());
        assertEquals("CAT1", retrieved.getCodeCategorie());
        assertEquals("Informatique", retrieved.getLibelleCategorie());
    }

    @Test
    void retrieveAllCategorieProduitsReturnsPersistedCategories() {
        categorieProduitService.addCategorieProduit(newCategorie("CAT1", "Informatique"));
        categorieProduitService.addCategorieProduit(newCategorie("CAT2", "Mobilier"));

        List<CategorieProduit> categories = categorieProduitService.retrieveAllCategorieProduits();

        assertEquals(2, categories.size());
    }

    @Test
    void updateAndDeleteCategorieProduitUseDatabase() {
        CategorieProduit categorie = categorieProduitService.addCategorieProduit(newCategorie("CAT1", "Informatique"));
        categorie.setLibelleCategorie("Electronique");
        categorieProduitService.updateCategorieProduit(categorie);

        assertEquals("Electronique",
                categorieProduitService.retrieveCategorieProduit(categorie.getIdCategorieProduit()).getLibelleCategorie());

        categorieProduitService.deleteCategorieProduit(categorie.getIdCategorieProduit());

        assertNull(categorieProduitService.retrieveCategorieProduit(categorie.getIdCategorieProduit()));
    }
}