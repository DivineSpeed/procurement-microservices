package tn.esprit.rh.produit.cqrs.api;

import tn.esprit.rh.produit.dto.ProduitDTO;

/**
 * A change applied by the projection to one produit of the read model, pushed to WatchProduitQuery subscribers.
 *
 * @param correlationId id of the command that caused the event (Axon copies it into the event's metadata):
 *                      lets a waiting endpoint recognise ITS change; null in the initial (current state) answer
 * @param produit       the produit as the read model now holds it; null when deleted or unknown
 */
public record ProduitChange(Long idProduit, String correlationId, ProduitDTO produit) {
}
