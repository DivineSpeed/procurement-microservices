package tn.esprit.rh.operateur.dto.mapper;

import org.junit.jupiter.api.Test;
import tn.esprit.rh.operateur.dto.OperateurDTO;
import tn.esprit.rh.operateur.dto.OperateurRequestDTO;
import tn.esprit.rh.operateur.entities.Operateur;

import static org.junit.jupiter.api.Assertions.*;
import static tn.esprit.rh.operateur.dto.mapper.OperateurMapper.PASSWORD_ENCODER;

/**
 * Pure unit tests (no Spring) of OperateurMapper (from the monolith's DtoMappersTest), adapted to the BCrypt change:
 * the stored value is a hash that matches the clear password, never the clear password itself.
 */
class OperateurMappersTest {

    @Test
    void mappersReturnNullForNullInput() {
        assertNull(OperateurMapper.toDTO(null));
        assertNull(OperateurMapper.toEntity(null));
    }

    @Test
    void updateEntityKeepsTheHashWhenNoPasswordIsProvided() {
        Operateur existing = new Operateur();
        existing.setIdOperateur(2L);
        String hash = PASSWORD_ENCODER.encode("secret");
        existing.setPassword(hash);

        OperateurMapper.updateEntity(existing, new OperateurRequestDTO(2L, "Salhi", "Ahmed", null));

        assertEquals(hash, existing.getPassword(), "no password in the request: the stored hash is unchanged");
        assertEquals("Salhi", existing.getNom());
        assertEquals("Ahmed", existing.getPrenom());
    }

    @Test
    void updateEntityHashesTheNewPassword() {
        Operateur existing = new Operateur();
        existing.setPassword(PASSWORD_ENCODER.encode("old"));

        OperateurMapper.updateEntity(existing, new OperateurRequestDTO(2L, "N", "P", "new"));

        assertNotEquals("new", existing.getPassword(), "the clear text is never stored");
        assertTrue(PASSWORD_ENCODER.matches("new", existing.getPassword()));
        assertFalse(PASSWORD_ENCODER.matches("old", existing.getPassword()));
    }

    @Test
    void toEntityHashesThePasswordAndToDtoExposesNameOnly() {
        Operateur entity = OperateurMapper.toEntity(new OperateurRequestDTO(1L, "Nom", "Prenom", "pwd"));

        assertTrue(entity.getPassword().startsWith("$2"), "BCrypt hash format ($2a$/$2b$...)");
        assertTrue(PASSWORD_ENCODER.matches("pwd", entity.getPassword()));

        OperateurDTO dto = OperateurMapper.toDTO(entity);
        assertEquals(1L, dto.getIdOperateur());
        assertEquals("Nom", dto.getNom());
        assertEquals("Prenom", dto.getPrenom());
    }

    @Test
    void sameClearPasswordGivesDifferentHashes() {
        String h1 = OperateurMapper.toEntity(new OperateurRequestDTO(null, "A", "B", "pwd")).getPassword();
        String h2 = OperateurMapper.toEntity(new OperateurRequestDTO(null, "C", "D", "pwd")).getPassword();

        assertNotEquals(h1, h2, "BCrypt salts every hash: equal passwords are not visible in the database");
    }
}
