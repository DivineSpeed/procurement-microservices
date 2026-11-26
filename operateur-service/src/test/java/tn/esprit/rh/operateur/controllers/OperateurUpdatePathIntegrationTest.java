package tn.esprit.rh.operateur.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.operateur.dto.OperateurDTO;
import tn.esprit.rh.operateur.dto.OperateurRequestDTO;
import tn.esprit.rh.operateur.entities.Operateur;
import tn.esprit.rh.operateur.repositories.OperateurRepository;
import tn.esprit.rh.operateur.services.OperateurServiceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static tn.esprit.rh.operateur.dto.mapper.OperateurMapper.PASSWORD_ENCODER;

/** Database-level proof (H2): the password is stored hashed and survives a modify without password. */
@DataJpaTest
@Import({OperateurServiceImpl.class, OperateurController.class})
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class OperateurUpdatePathIntegrationTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private OperateurController operateurController;
    @Autowired
    private OperateurRepository operateurRepository;

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    @Test
    void addOperateurStoresAHashNotTheClearPassword() {
        OperateurDTO created = operateurController.addOperateur(new OperateurRequestDTO(null, "Salhi", "Ahmed", "pwd"));
        flushAndClear();

        Operateur reloaded = operateurRepository.findById(created.getIdOperateur()).orElseThrow(AssertionError::new);
        assertNotEquals("pwd", reloaded.getPassword());
        assertTrue(PASSWORD_ENCODER.matches("pwd", reloaded.getPassword()));
    }

    @Test
    void modifyOperateurKeepsTheStoredHashWhenNoPasswordIsSent() {
        OperateurDTO created = operateurController.addOperateur(new OperateurRequestDTO(null, "Salhi", "Ahmed", "pwd"));
        flushAndClear();
        String hashBefore = operateurRepository.findById(created.getIdOperateur()).orElseThrow(AssertionError::new).getPassword();
        flushAndClear();

        operateurController.modifyOperateur(new OperateurRequestDTO(created.getIdOperateur(), "Ben Salah", "Ahmed", null));
        flushAndClear();

        Operateur reloaded = operateurRepository.findById(created.getIdOperateur()).orElseThrow(AssertionError::new);
        assertEquals("Ben Salah", reloaded.getNom());
        assertEquals(hashBefore, reloaded.getPassword(), "password unchanged when not provided");
    }
}
