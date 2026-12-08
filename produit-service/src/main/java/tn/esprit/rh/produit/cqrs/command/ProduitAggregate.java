package tn.esprit.rh.produit.cqrs.command;

import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;
import tn.esprit.rh.produit.cqrs.api.*;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;
import static org.axonframework.modelling.command.AggregateLifecycle.markDeleted;

/**
 * The Produit aggregate: the business logic of the command side (CQRS), EVENT-SOURCED.
 * - A @CommandHandler checks the rules and, if the command is accepted, only APPLIES an event (it changes nothing
 *   itself); a refused command throws and no event is stored.
 * - An @EventSourcingHandler changes the state. Axon calls them when the event is applied AND every time the
 *   aggregate is loaded: its state is rebuilt by replaying its own events from Axon Server (no produit table on
 *   this side).
 * - The state kept is only what the decisions need: the id, and "deleted" (markDeleted: Axon then refuses every
 *   later command with AggregateDeletedException). The read model (produit table) is built by ProduitProjection.
 */
@Aggregate
@NoArgsConstructor // required by Axon: an empty instance, then the events are replayed into it
public class ProduitAggregate {

	@AggregateIdentifier
	private Long idProduit;

	@CommandHandler
	public ProduitAggregate(CreateProduitCommand command) {
		requireValid(command.codeProduit(), command.prix());
		apply(new ProduitCreatedEvent(command.idProduit(), command.codeProduit(), command.libelleProduit(),
				command.prix()));
	}

	/** A produit from before CQRS: recorded as it was, no rule applied (prix 0 or no code are facts of the past). */
	@CommandHandler
	public ProduitAggregate(ImportProduitCommand command) {
		apply(new ProduitImportedEvent(command.idProduit(), command.codeProduit(), command.libelleProduit(),
				command.prix(), command.idStock(), command.idCategorieProduit(), command.dateCreation(),
				command.dateDerniereModification()));
	}

	@CommandHandler
	public void handle(UpdateProduitCommand command) {
		requireValid(command.codeProduit(), command.prix());
		apply(new ProduitUpdatedEvent(idProduit, command.codeProduit(), command.libelleProduit(), command.prix()));
	}

	@CommandHandler
	public void handle(DeleteProduitCommand command) {
		apply(new ProduitDeletedEvent(idProduit));
	}

	@CommandHandler
	public void handle(AssignProduitToStockCommand command, ProduitReferences references) {
		references.requireStock(command.idStock());
		apply(new ProduitAssignedToStockEvent(idProduit, command.idStock()));
	}

	@CommandHandler
	public void handle(AssignProduitToCategorieCommand command, ProduitReferences references) {
		references.requireCategorie(command.idCategorieProduit());
		apply(new ProduitAssignedToCategorieEvent(idProduit, command.idCategorieProduit()));
	}

	@EventSourcingHandler
	void on(ProduitCreatedEvent event) {
		this.idProduit = event.idProduit();
	}

	@EventSourcingHandler
	void on(ProduitImportedEvent event) {
		this.idProduit = event.idProduit();
	}

	@EventSourcingHandler
	void on(ProduitDeletedEvent event) {
		markDeleted();
	}

	/** Business rules of a produit's values: a code, and a price strictly positive (facture-service prices invoice
	 *  lines with it and rejects a price <= 0 as an incorrect response). */
	private static void requireValid(String codeProduit, float prix) {
		if (codeProduit == null || codeProduit.isBlank()) {
			throw new ProduitException(ProduitError.INVALID, "codeProduit is required");
		}
		if (!(prix > 0)) {
			throw new ProduitException(ProduitError.INVALID, "prix must be > 0 (was " + prix + ")");
		}
	}
}
