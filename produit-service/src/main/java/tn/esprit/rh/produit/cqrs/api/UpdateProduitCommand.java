package tn.esprit.rh.produit.cqrs.api;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

/** Command: change a produit's code, libelle and prix (its stock and categorie are kept). */
public record UpdateProduitCommand(
		@TargetAggregateIdentifier Long idProduit,
		String codeProduit,
		String libelleProduit,
		float prix) {
}
