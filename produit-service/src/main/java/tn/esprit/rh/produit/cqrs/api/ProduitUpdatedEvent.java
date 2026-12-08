package tn.esprit.rh.produit.cqrs.api;

/** Event: a produit's code, libelle and prix changed. Its timestamp is the new dateDerniereModification. */
public record ProduitUpdatedEvent(Long idProduit, String codeProduit, String libelleProduit, float prix) {
}
