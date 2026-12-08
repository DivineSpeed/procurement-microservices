package tn.esprit.rh.produit.cqrs.api;

/** Event: a produit was deleted (the aggregate is marked deleted, the projection removes the row). */
public record ProduitDeletedEvent(Long idProduit) {
}
