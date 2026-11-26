package tn.esprit.rh.operateur.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.operateur.entities.Operateur;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@DataJpaTest
@Import(OperateurServiceImpl.class)
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class OperateurServiceImplIntegrationTest {

    @Autowired
    private IOperateurService operateurService;

    @BeforeEach
    void cleanDatabase() {
        operateurService.retrieveAllOperateurs().forEach(operateur ->
                operateurService.deleteOperateur(operateur.getIdOperateur()));
    }

    @Test
    void addAndRetrieveOperateurUsesDatabase() {
        Operateur saved = operateurService.addOperateur(new Operateur(null, "Ada", "Lovelace", "secret"));

        assertNotNull(saved.getIdOperateur());
        Operateur retrieved = operateurService.retrieveOperateur(saved.getIdOperateur());
        assertEquals("Ada", retrieved.getNom());
        assertEquals("Lovelace", retrieved.getPrenom());
    }

    @Test
    void retrieveAllOperateursReturnsPersistedOperateurs() {
        operateurService.addOperateur(new Operateur(null, "Grace", "Hopper", "secret"));
        operateurService.addOperateur(new Operateur(null, "Alan", "Turing", "secret"));

        List<Operateur> operateurs = operateurService.retrieveAllOperateurs();

        assertEquals(2, operateurs.size());
    }

    @Test
    void updateAndDeleteOperateurUseDatabase() {
        Operateur operateur = operateurService.addOperateur(new Operateur(null, "Ada", "Lovelace", "secret"));
        operateur.setNom("Augusta");
        operateurService.updateOperateur(operateur);

        assertEquals("Augusta", operateurService.retrieveOperateur(operateur.getIdOperateur()).getNom());

        operateurService.deleteOperateur(operateur.getIdOperateur());

        assertNull(operateurService.retrieveOperateur(operateur.getIdOperateur()));
    }
}