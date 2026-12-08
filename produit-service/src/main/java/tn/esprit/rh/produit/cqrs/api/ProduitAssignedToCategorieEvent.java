package tn.esprit.rh.produit.cqrs.api;

/** Event: a produit was classified in a categorie. */
public record ProduitAssignedToCategorieEvent(Long idProduit, Long idCategorieProduit) {
}
