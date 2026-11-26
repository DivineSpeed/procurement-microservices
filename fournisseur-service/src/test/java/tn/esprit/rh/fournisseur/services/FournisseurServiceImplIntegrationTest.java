package tn.esprit.rh.fournisseur.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.fournisseur.entities.CategorieFournisseur;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;
import tn.esprit.rh.fournisseur.repositories.SecteurActiviteRepository;

import jakarta.persistence.EntityManager;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(FournisseurServiceImpl.class)
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class FournisseurServiceImplIntegrationTest {

    @Autowired
    private IFournisseurService fournisseurService;

    @Autowired
    private SecteurActiviteRepository secteurActiviteRepository;

    @Autowired
    private EntityManager em;

    @BeforeEach
    void cleanDatabase() {
        fournisseurService.retrieveAllFournisseurs().forEach(f ->
                fournisseurService.deleteFournisseur(f.getIdFournisseur()));
        em.flush();
        em.clear();
    }

    private Fournisseur newFournisseur(String code, String libelle, CategorieFournisseur categorie) {
        Fournisseur f = new Fournisseur();
        f.setCode(code);
        f.setLibelle(libelle);
        f.setCategorieFournisseur(categorie);
        f.setSecteurActivites(new HashSet<>());
        return f;
    }

    // ---------------------------------------------------------------
    // add + retrieve
    // ---------------------------------------------------------------

    @Test
    void addAndRetrieveFournisseurUsesDatabase() {
        Fournisseur saved = fournisseurService.addFournisseur(
                newFournisseur("F001", "Fournisseur A", CategorieFournisseur.ORDINAIRE));
        em.flush();
        em.clear();

        assertNotNull(saved.getIdFournisseur());

        Fournisseur retrieved = fournisseurService.retrieveFournisseur(saved.getIdFournisseur());
        assertNotNull(retrieved);
        assertEquals("F001", retrieved.getCode());
        assertEquals("Fournisseur A", retrieved.getLibelle());
        assertEquals(CategorieFournisseur.ORDINAIRE, retrieved.getCategorieFournisseur());
        // cascade ALL : le détail est persisté avec le fournisseur
        assertNotNull(retrieved.getDetailFournisseur());
        assertNotNull(retrieved.getDetailFournisseur().getDateDebutCollaboration());
    }

    @Test
    void addFournisseurPersistsEnumCategorieConventionne() {
        Fournisseur saved = fournisseurService.addFournisseur(
                newFournisseur("F002", "Fournisseur B", CategorieFournisseur.CONVENTIONNE));
        em.flush();
        em.clear();

        assertEquals(CategorieFournisseur.CONVENTIONNE,
                fournisseurService.retrieveFournisseur(saved.getIdFournisseur()).getCategorieFournisseur());
    }

    // ---------------------------------------------------------------
    // retrieveAllFournisseurs
    // ---------------------------------------------------------------

    @Test
    void retrieveAllFournisseursReturnsEmptyListWhenDatabaseIsEmpty() {
        assertTrue(fournisseurService.retrieveAllFournisseurs().isEmpty());
    }

    @Test
    void retrieveAllFournisseursReturnsPersistedFournisseurs() {
        fournisseurService.addFournisseur(newFournisseur("F001", "A", CategorieFournisseur.ORDINAIRE));
        fournisseurService.addFournisseur(newFournisseur("F002", "B", CategorieFournisseur.CONVENTIONNE));
        em.flush();

        List<Fournisseur> fournisseurs = fournisseurService.retrieveAllFournisseurs();

        assertEquals(2, fournisseurs.size());
    }

    // ---------------------------------------------------------------
    // update + delete
    // ---------------------------------------------------------------

    @Test
    void updateAndDeleteFournisseurUseDatabase() {
        Fournisseur fournisseur = fournisseurService.addFournisseur(
                newFournisseur("F003", "Avant", CategorieFournisseur.ORDINAIRE));
        em.flush();

        fournisseur.setLibelle("Après");
        fournisseur.setCategorieFournisseur(CategorieFournisseur.CONVENTIONNE);
        fournisseurService.updateFournisseur(fournisseur);
        em.flush();
        em.clear();

        Fournisseur updated = fournisseurService.retrieveFournisseur(fournisseur.getIdFournisseur());
        assertEquals("Après", updated.getLibelle());
        assertEquals(CategorieFournisseur.CONVENTIONNE, updated.getCategorieFournisseur());

        fournisseurService.deleteFournisseur(fournisseur.getIdFournisseur());
        em.flush();
        em.clear();

        assertNull(fournisseurService.retrieveFournisseur(fournisseur.getIdFournisseur()));
    }

    // ---------------------------------------------------------------
    // retrieveFournisseur — inexistant
    // ---------------------------------------------------------------

    @Test
    void retrieveFournisseurReturnsNullWhenDoesNotExist() {
        assertNull(fournisseurService.retrieveFournisseur(9999L));
    }

    // ---------------------------------------------------------------
    // assignSecteurActiviteToFournisseur
    // ---------------------------------------------------------------

    @Test
    void assignSecteurActiviteToFournisseurPersistsAssociation() {
        Fournisseur fournisseur = fournisseurService.addFournisseur(
                newFournisseur("F004", "Fournisseur C", CategorieFournisseur.ORDINAIRE));

        SecteurActivite secteur = new SecteurActivite();
        secteur.setCodeSecteurActivite("SEC01");
        secteur.setLibelleSecteurActivite("Informatique");
        secteur = secteurActiviteRepository.save(secteur);
        em.flush();
        em.clear();

        fournisseurService.assignSecteurActiviteToFournisseur(
                secteur.getIdSecteurActivite(), fournisseur.getIdFournisseur());
        em.flush();
        em.clear();

        Fournisseur retrieved = fournisseurService.retrieveFournisseur(fournisseur.getIdFournisseur());
        assertEquals(1, retrieved.getSecteurActivites().size());
        assertEquals("SEC01",
                retrieved.getSecteurActivites().iterator().next().getCodeSecteurActivite());
    }

    @Test
    void assignSecteurActiviteToUnknownFournisseurThrowsNullPointerException() {
        SecteurActivite secteur = new SecteurActivite();
        secteur.setCodeSecteurActivite("SEC02");
        secteur.setLibelleSecteurActivite("Finance");
        SecteurActivite saved = secteurActiviteRepository.save(secteur);

        assertThrows(NullPointerException.class,
                () -> fournisseurService.assignSecteurActiviteToFournisseur(
                        saved.getIdSecteurActivite(), 9999L));
    }
}