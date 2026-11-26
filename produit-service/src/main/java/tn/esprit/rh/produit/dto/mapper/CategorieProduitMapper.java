package tn.esprit.rh.produit.dto.mapper;

import tn.esprit.rh.produit.dto.CategorieProduitDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;

public class CategorieProduitMapper {

    private CategorieProduitMapper() {}

    public static CategorieProduitDTO toDTO(CategorieProduit categorieProduit) {
        if (categorieProduit == null) return null;
        CategorieProduitDTO dto = new CategorieProduitDTO();
        dto.setIdCategorieProduit(categorieProduit.getIdCategorieProduit());
        dto.setCodeCategorie(categorieProduit.getCodeCategorie());
        dto.setLibelleCategorie(categorieProduit.getLibelleCategorie());
        return dto;
    }

    public static CategorieProduit toEntity(CategorieProduitDTO dto) {
        if (dto == null) return null;
        CategorieProduit categorieProduit = new CategorieProduit();
        categorieProduit.setIdCategorieProduit(dto.getIdCategorieProduit());
        updateEntity(categorieProduit, dto);
        return categorieProduit;
    }

    /** Copies the scalar fields onto an existing entity; the id and the produits relation are left untouched. */
    public static void updateEntity(CategorieProduit target, CategorieProduitDTO dto) {
        target.setCodeCategorie(dto.getCodeCategorie());
        target.setLibelleCategorie(dto.getLibelleCategorie());
    }
}
