package tn.esprit.rh.produit.cqrs.api;

import java.time.Instant;

/** Event: a produit that existed before CQRS was imported, with its original values, links and dates. */
public record ProduitImportedEvent(
		Long idProduit,
		String codeProduit,
		String libelleProduit,
		float prix,
		Long idStock,
		Long idCategorieProduit,
		Instant dateCreation,
		Instant dateDerniereModification) {
}
