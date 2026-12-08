package tn.esprit.rh.produit.cqrs.api;

/** Event: a produit was created. Its timestamp (Axon's event timestamp) is the produit's dateCreation. */
public record ProduitCreatedEvent(Long idProduit, String codeProduit, String libelleProduit, float prix) {
}
