package tn.esprit.rh.produit.cqrs.api;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;

/**
 * Command: bring a produit that existed before CQRS (a row of produit_db with no event yet) into the event store,
 * with its id, values, links and dates unchanged (ProduitImporter). Recorded as it was: no business rule applied
 * (it is a fact of the past). Dates may be null (the monolith never set dateCreation).
 */
public record ImportProduitCommand(
		@TargetAggregateIdentifier Long idProduit,
		String codeProduit,
		String libelleProduit,
		float prix,
		Long idStock,
		Long idCategorieProduit,
		Instant dateCreation,
		Instant dateDerniereModification) {
}
