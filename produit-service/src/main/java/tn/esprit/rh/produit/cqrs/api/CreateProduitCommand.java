package tn.esprit.rh.produit.cqrs.api;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

/**
 * Command: create a produit. The id is allocated by the command side before sending (ProduitIdAllocator), so the
 * aggregate identifier is the produit's Long id (front, facture-service and invoice lines use it).
 * No dates: the creation time is the event's own timestamp.
 */
public record CreateProduitCommand(
		@TargetAggregateIdentifier Long idProduit,
		String codeProduit,
		String libelleProduit,
		float prix) {
}
