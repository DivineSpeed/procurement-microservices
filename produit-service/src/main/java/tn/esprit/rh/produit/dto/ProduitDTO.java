package tn.esprit.rh.produit.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
@NoArgsConstructor
public class ProduitDTO {
    private Long idProduit;
    private String codeProduit;
    private String libelleProduit;
    private float prix;
    private Date dateCreation;
    private Date dateDerniereModification;

    // #71, output only: the produit's stock and categorie as the read model has them (set by the assign commands).
    // The commands never read them (create/modify take code, libelle, prix). Not marked read-only for Jackson: this
    // DTO also travels in ProduitChange through Axon Server (read-your-writes), where they must survive the JSON.
    private Long idStock;
    private String libelleStock;
    private Long idCategorieProduit;
    private String libelleCategorie;

    /** The six fields the API had before #71 (positional calls in the command controller and the tests). */
    public ProduitDTO(Long idProduit, String codeProduit, String libelleProduit, float prix, Date dateCreation,
                      Date dateDerniereModification) {
        this.idProduit = idProduit;
        this.codeProduit = codeProduit;
        this.libelleProduit = libelleProduit;
        this.prix = prix;
        this.dateCreation = dateCreation;
        this.dateDerniereModification = dateDerniereModification;
    }
}
