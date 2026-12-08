package tn.esprit.rh.produit.cqrs.api;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

/** Command (new in #61): classify a produit in a categorie (the categorie must exist). */
public record AssignProduitToCategorieCommand(@TargetAggregateIdentifier Long idProduit, Long idCategorieProduit) {
}
