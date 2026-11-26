package tn.esprit.rh.produit.dto.mapper;

import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.entities.Produit;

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
     * Copies the client-editable fields of the DTO onto an existing (loaded) entity.
     * Left untouched: the id, the relations (stock, categorieProduit) and the dates, which the service sets
     * (dateCreation on create, dateDerniereModification on update): a client can no longer erase or fake them.
     */
    public static void updateEntity(Produit target, ProduitDTO dto) {
        target.setCodeProduit(dto.getCodeProduit());
        target.setLibelleProduit(dto.getLibelleProduit());
        target.setPrix(dto.getPrix());
    }
}
