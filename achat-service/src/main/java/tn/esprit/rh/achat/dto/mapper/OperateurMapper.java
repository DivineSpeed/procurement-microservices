package tn.esprit.rh.achat.dto.mapper;

import tn.esprit.rh.achat.dto.OperateurDTO;
import tn.esprit.rh.achat.dto.OperateurRequestDTO;
import tn.esprit.rh.achat.entities.Operateur;

public class OperateurMapper {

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

    /** Request DTO to entity (password included for persistence) */
    public static Operateur toEntity(OperateurRequestDTO dto) {
        if (dto == null) return null;
        Operateur operateur = new Operateur();
        operateur.setIdOperateur(dto.getIdOperateur());
        operateur.setNom(dto.getNom());
        operateur.setPrenom(dto.getPrenom());
        operateur.setPassword(dto.getPassword());
        return operateur;
    }

    /**
     * Copies the scalar fields onto an existing entity; the id and the factures relation are left untouched.
     * The password is replaced only when the request provides one (responses never return it).
     */
    public static void updateEntity(Operateur target, OperateurRequestDTO dto) {
        target.setNom(dto.getNom());
        target.setPrenom(dto.getPrenom());
        if (dto.getPassword() != null) {
            target.setPassword(dto.getPassword());
        }
    }
}
