package tn.esprit.rh.fournisseur.dto.mapper;

import tn.esprit.rh.fournisseur.dto.FournisseurDTO;
import tn.esprit.rh.fournisseur.entities.DetailFournisseur;
import tn.esprit.rh.fournisseur.entities.Fournisseur;

public class FournisseurMapper {

    private FournisseurMapper() {}

    public static FournisseurDTO toDTO(Fournisseur fournisseur) {
        if (fournisseur == null) return null;
        FournisseurDTO dto = new FournisseurDTO();
        dto.setIdFournisseur(fournisseur.getIdFournisseur());
        dto.setCode(fournisseur.getCode());
        dto.setLibelle(fournisseur.getLibelle());
        dto.setCategorieFournisseur(fournisseur.getCategorieFournisseur());
        if (fournisseur.getDetailFournisseur() != null) {
            dto.setEmail(fournisseur.getDetailFournisseur().getEmail());
            dto.setAdresse(fournisseur.getDetailFournisseur().getAdresse());
            dto.setMatricule(fournisseur.getDetailFournisseur().getMatricule());
        }
        return dto;
    }

    public static Fournisseur toEntity(FournisseurDTO dto) {
        if (dto == null) return null;
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setIdFournisseur(dto.getIdFournisseur());
        updateEntity(fournisseur, dto);
        return fournisseur;
    }

    /**
     * Copies the scalar fields onto an existing entity. The id and secteurActivites are left untouched.
     * The existing DetailFournisseur is updated in place, so its id and dateDebutCollaboration are kept;
     * a new one is created only if the fournisseur has none.
     */
    public static void updateEntity(Fournisseur target, FournisseurDTO dto) {
        target.setCode(dto.getCode());
        target.setLibelle(dto.getLibelle());
        target.setCategorieFournisseur(dto.getCategorieFournisseur());
        applyDetail(target, dto);
    }

    /** Writes the flattened detail fields (email, adresse, matricule) onto the fournisseur's DetailFournisseur. */
    public static void applyDetail(Fournisseur target, FournisseurDTO dto) {
        DetailFournisseur detail = target.getDetailFournisseur();
        if (detail == null) {
            detail = new DetailFournisseur();
            target.setDetailFournisseur(detail);
        }
        detail.setEmail(dto.getEmail());
        detail.setAdresse(dto.getAdresse());
        detail.setMatricule(dto.getMatricule());
    }

    /** True when the DTO carries at least one detail field. */
    public static boolean hasDetail(FournisseurDTO dto) {
        return dto.getEmail() != null || dto.getAdresse() != null || dto.getMatricule() != null;
    }
}
