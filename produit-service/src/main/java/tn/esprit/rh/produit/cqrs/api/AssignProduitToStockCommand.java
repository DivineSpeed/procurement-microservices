package tn.esprit.rh.produit.cqrs.api;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

/** Command: put a produit in a stock (the stock must exist). */
public record AssignProduitToStockCommand(@TargetAggregateIdentifier Long idProduit, Long idStock) {
}
