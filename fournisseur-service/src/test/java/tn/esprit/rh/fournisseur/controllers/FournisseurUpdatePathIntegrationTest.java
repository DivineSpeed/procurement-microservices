package tn.esprit.rh.fournisseur.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.fournisseur.dto.FournisseurDTO;
import tn.esprit.rh.fournisseur.entities.CategorieFournisseur;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;
import tn.esprit.rh.fournisseur.repositories.FournisseurRepository;
import tn.esprit.rh.fournisseur.repositories.SecteurActiviteRepository;
import tn.esprit.rh.fournisseur.services.FournisseurServiceImpl;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Database-level proof (H2) that create/modify keep the secteurs (ManyToMany) and the DetailFournisseur row (OneToOne)
 * (from the monolith's UpdatePathIntegrationTest).
 */
@DataJpaTest
@Import({FournisseurServiceImpl.class, FournisseurRestController.class})
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class FournisseurUpdatePathIntegrationTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private FournisseurRestController fournisseurController;
    @Autowired
    private FournisseurRepository fournisseurRepository;
    @Autowired
    private SecteurActiviteRepository secteurActiviteRepository;

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    @Test
    void modifyFournisseurKeepsSecteursAndDetailIdInDatabase() {
        SecteurActivite secteur = new SecteurActivite();
        secteur.setCodeSecteurActivite("S1");
        secteur.setLibelleSecteurActivite("Industrie");
        secteur = secteurActiviteRepository.save(secteur);
        FournisseurDTO created = fournisseurController.addFournisseur(
                new FournisseurDTO(null, "F1", "Fournisseur 1", CategorieFournisseur.ORDINAIRE, "old@f1.tn", "Tunis", "M1"));
        Fournisseur fournisseur = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        fournisseur.setSecteurActivites(new HashSet<>(Collections.singleton(secteur)));
        fournisseurRepository.save(fournisseur);
        flushAndClear();
        Fournisseur before = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        Long detailId = before.getDetailFournisseur().getIdDetailFournisseur();
        Date dateDebut = before.getDetailFournisseur().getDateDebutCollaboration();
        flushAndClear();

        fournisseurController.modifyFournisseur(new FournisseurDTO(created.getIdFournisseur(), "F1", "Fournisseur Un",
                CategorieFournisseur.CONVENTIONNE, "new@f1.tn", "Sfax", "M1"));
        flushAndClear();

        Fournisseur reloaded = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        assertEquals("Fournisseur Un", reloaded.getLibelle());
        assertEquals(CategorieFournisseur.CONVENTIONNE, reloaded.getCategorieFournisseur());
        assertEquals(1, reloaded.getSecteurActivites().size(), "secteurs must survive the update");
        assertEquals(detailId, reloaded.getDetailFournisseur().getIdDetailFournisseur(), "same DetailFournisseur row");
        assertEquals(dateDebut, reloaded.getDetailFournisseur().getDateDebutCollaboration(), "collaboration start date unchanged");
        assertEquals("new@f1.tn", reloaded.getDetailFournisseur().getEmail());
        assertEquals("Sfax", reloaded.getDetailFournisseur().getAdresse());
    }

    @Test
    void addFournisseurPersistsDetailFieldsAndCollaborationDate() {
        FournisseurDTO created = fournisseurController.addFournisseur(
                new FournisseurDTO(null, "F2", "Fournisseur 2", CategorieFournisseur.ORDINAIRE, "contact@f2.tn", "Sousse", "M2"));
        flushAndClear();

        Fournisseur reloaded = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        assertNotNull(reloaded.getDetailFournisseur());
        assertEquals("contact@f2.tn", reloaded.getDetailFournisseur().getEmail());
        assertEquals("Sousse", reloaded.getDetailFournisseur().getAdresse());
        assertEquals("M2", reloaded.getDetailFournisseur().getMatricule());
        assertNotNull(reloaded.getDetailFournisseur().getDateDebutCollaboration());
    }
}
