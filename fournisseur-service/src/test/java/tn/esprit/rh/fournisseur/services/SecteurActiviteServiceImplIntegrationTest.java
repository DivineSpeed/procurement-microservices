package tn.esprit.rh.fournisseur.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@DataJpaTest
@Import(SecteurActiviteServiceImpl.class)
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class SecteurActiviteServiceImplIntegrationTest {

    @Autowired
    private ISecteurActiviteService secteurActiviteService;

    @BeforeEach
    void cleanDatabase() {
        secteurActiviteService.retrieveAllSecteurActivite().forEach(secteur ->
                secteurActiviteService.deleteSecteurActivite(secteur.getIdSecteurActivite()));
    }

    @Test
    void addAndRetrieveSecteurActiviteUsesDatabase() {
        SecteurActivite saved = secteurActiviteService.addSecteurActivite(
                new SecteurActivite(null, "INFO", "Informatique", null));

        assertNotNull(saved.getIdSecteurActivite());
        SecteurActivite retrieved = secteurActiviteService.retrieveSecteurActivite(saved.getIdSecteurActivite());
        assertEquals("INFO", retrieved.getCodeSecteurActivite());
        assertEquals("Informatique", retrieved.getLibelleSecteurActivite());
    }

    @Test
    void retrieveAllSecteurActiviteReturnsPersistedSecteurs() {
        secteurActiviteService.addSecteurActivite(new SecteurActivite(null, "INFO", "Informatique", null));
        secteurActiviteService.addSecteurActivite(new SecteurActivite(null, "TEXT", "Textile", null));

        List<SecteurActivite> secteurs = secteurActiviteService.retrieveAllSecteurActivite();

        assertEquals(2, secteurs.size());
    }

    @Test
    void updateAndDeleteSecteurActiviteUseDatabase() {
        SecteurActivite secteur = secteurActiviteService.addSecteurActivite(
                new SecteurActivite(null, "INFO", "Informatique", null));
        secteur.setLibelleSecteurActivite("Informatique et telecoms");
        secteurActiviteService.updateSecteurActivite(secteur);

        assertEquals("Informatique et telecoms",
                secteurActiviteService.retrieveSecteurActivite(secteur.getIdSecteurActivite())
                        .getLibelleSecteurActivite());

        secteurActiviteService.deleteSecteurActivite(secteur.getIdSecteurActivite());

        assertNull(secteurActiviteService.retrieveSecteurActivite(secteur.getIdSecteurActivite()));
    }
}