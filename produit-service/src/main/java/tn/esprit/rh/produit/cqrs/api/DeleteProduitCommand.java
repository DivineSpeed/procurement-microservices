package tn.esprit.rh.produit.cqrs.api;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

/** Command: delete a produit. Its events stay in the event store; the aggregate refuses any later command. */
public record DeleteProduitCommand(@TargetAggregateIdentifier Long idProduit) {
}
