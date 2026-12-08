package tn.esprit.rh.produit.dto.mapper;

import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.entities.Produit;

/**
 * Read model -> API. Since CQRS (Phase 7) only this direction exists: a client's ProduitDTO is turned into a
 * command (ProduitCommandController), never copied onto an entity; the dates come from the events, never from the
 * client.
 */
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
}
