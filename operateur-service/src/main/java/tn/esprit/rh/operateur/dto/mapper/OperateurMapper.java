package tn.esprit.rh.operateur.dto.mapper;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.esprit.rh.operateur.dto.OperateurDTO;
import tn.esprit.rh.operateur.dto.OperateurRequestDTO;
import tn.esprit.rh.operateur.entities.Operateur;

public class OperateurMapper {

    /**
     * BCrypt: salted, deliberately slow hash; the clear password is never stored (the monolith stored it as is).
     * A hash is only computed when the request carries a password, so an unchanged password keeps its hash.
     */
    public static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private OperateurMapper() {}

    /** Entity to response DTO (password excluded) */
    public static OperateurDTO toDTO(Operateur operateur) {
        if (operateur == null) return null;
        OperateurDTO dto = new OperateurDTO();
        dto.setIdOperateur(operateur.getIdOperateur());
        dto.setNom(operateur.getNom());
        dto.setPrenom(operateur.getPrenom());
        return dto;
    }

    /** Request DTO to entity (password hashed for persistence) */
    public static Operateur toEntity(OperateurRequestDTO dto) {
        if (dto == null) return null;
        Operateur operateur = new Operateur();
        operateur.setIdOperateur(dto.getIdOperateur());
        operateur.setNom(dto.getNom());
        operateur.setPrenom(dto.getPrenom());
        if (dto.getPassword() != null) {
            operateur.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
        }
        return operateur;
    }

    /**
     * Copies the scalar fields onto an existing entity; the id is left untouched.
     * The password is replaced (hashed) only when the request provides one (responses never return it).
     */
    public static void updateEntity(Operateur target, OperateurRequestDTO dto) {
        target.setNom(dto.getNom());
        target.setPrenom(dto.getPrenom());
        if (dto.getPassword() != null) {
            target.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
        }
    }
}
