package tn.esprit.rh.achat.dto.mapper;

import tn.esprit.rh.achat.dto.ProduitDTO;
import tn.esprit.rh.achat.entities.Produit;

public class ProduitMapper {

    private ProduitMapper() {}

    public static ProduitDTO toDTO(Produit produit) {
        if (produit == null) return null;
        ProduitDTO dto = new ProduitDTO();
        dto.setIdProduit(produit.getIdProduit());
        dto.setCodeProduit(produit.getCodeProduit());
        dto.setLibelleProduit(produit.getLibelleProduit());
        dto.setPrix(produit.getPrix());
        dto.setDateCreation(produit.getDateCreation());
        dto.setDateDerniereModification(produit.getDateDerniereModification());
        return dto;
    }

    public static Produit toEntity(ProduitDTO dto) {
        if (dto == null) return null;
        Produit produit = new Produit();
        produit.setIdProduit(dto.getIdProduit());
        updateEntity(produit, dto);
        return produit;
    }

    /**
     * Copies the scalar fields of the DTO onto an existing (loaded) entity.
     * The id and the relations (stock, categorieProduit, detailFacture) are left untouched.
     */
    public static void updateEntity(Produit target, ProduitDTO dto) {
        target.setCodeProduit(dto.getCodeProduit());
        target.setLibelleProduit(dto.getLibelleProduit());
        target.setPrix(dto.getPrix());
        target.setDateCreation(dto.getDateCreation());
        target.setDateDerniereModification(dto.getDateDerniereModification());
    }
}
