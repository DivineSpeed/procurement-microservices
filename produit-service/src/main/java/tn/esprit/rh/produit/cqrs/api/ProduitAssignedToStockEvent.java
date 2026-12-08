package tn.esprit.rh.produit.cqrs.api;

/** Event: a produit was put in a stock. */
public record ProduitAssignedToStockEvent(Long idProduit, Long idStock) {
}
