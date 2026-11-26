package tn.esprit.rh.achat.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.achat.entities.Facture;
import tn.esprit.rh.achat.entities.Operateur;
import tn.esprit.rh.achat.repositories.FactureRepository;
import tn.esprit.rh.achat.repositories.OperateurRepository;

import java.util.Date;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Import({FactureServiceImpl.class, ReglementServiceImpl.class})
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class FactureServiceImplIntegrationTest {

    @Autowired
    private IFactureService factureService;

    @Autowired
    private FactureRepository factureRepository;

    @Autowired
    private OperateurRepository operateurRepository;

    @BeforeEach
    void cleanDatabase() {
        factureRepository.deleteAll();
    }

    private Facture newFacture(float montantFacture, float montantRemise) {
        Facture facture = new Facture();
        facture.setMontantFacture(montantFacture);
        facture.setMontantRemise(montantRemise);
        facture.setDateCreationFacture(new Date());
        facture.setArchivee(false);
        return facture;
    }

    @Test
    void addAndRetrieveFactureUsesDatabase() {
        Facture saved = factureService.addFacture(newFacture(100f, 10f));

        assertNotNull(saved.getIdFacture());
        Facture retrieved = factureService.retrieveFacture(saved.getIdFacture());
        assertEquals(100f, retrieved.getMontantFacture(), 0.001f);
        assertEquals(10f, retrieved.getMontantRemise(), 0.001f);
        assertFalse(retrieved.getArchivee());
    }

    @Test
    void retrieveFactureReturnsNullWhenFactureDoesNotExist() {
        assertNull(factureService.retrieveFacture(9999L));
    }

    @Test
    void retrieveAllFacturesReturnsPersistedFactures() {
        factureService.addFacture(newFacture(100f, 10f));
        factureService.addFacture(newFacture(200f, 20f));

        List<Facture> factures = factureService.retrieveAllFactures();

        assertEquals(2, factures.size());
    }

    @Test
    void cancelFactureMarksFactureAsArchived() {
        Facture facture = factureService.addFacture(newFacture(100f, 0f));

        factureService.cancelFacture(facture.getIdFacture());

        assertTrue(factureService.retrieveFacture(facture.getIdFacture()).getArchivee());
    }

    @Test
    void assignOperateurToFactureLinksOperateurAndFacture() {
        Facture facture = factureService.addFacture(newFacture(100f, 0f));
        Operateur operateur = operateurRepository.save(
                new Operateur(null, "Ada", "Lovelace", "secret", new HashSet<>()));

        factureService.assignOperateurToFacture(operateur.getIdOperateur(), facture.getIdFacture());

        Operateur reloaded = operateurRepository.findById(operateur.getIdOperateur()).get();
        assertEquals(1, reloaded.getFactures().size());
    }
}