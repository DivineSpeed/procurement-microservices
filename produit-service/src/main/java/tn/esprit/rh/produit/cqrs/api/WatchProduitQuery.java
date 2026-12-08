package tn.esprit.rh.produit.cqrs.api;

/**
 * Subscription query used for read-your-writes: a command endpoint subscribes to the changes of ONE produit before
 * sending its command, then waits for the change caused by that command (ProduitChange.correlationId).
 */
public record WatchProduitQuery(Long idProduit) {
}
