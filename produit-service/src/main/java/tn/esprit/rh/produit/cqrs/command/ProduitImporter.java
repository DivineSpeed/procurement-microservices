package tn.esprit.rh.produit.cqrs.command;

import lombok.extern.log4j.Log4j2;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.esprit.rh.produit.cqrs.api.ImportProduitCommand;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.repositories.ProduitRepository;

import java.time.Instant;
import java.util.Date;

/**
 * One-shot migration to event sourcing, at every startup but idempotent: a produit row of produit_db that has NO
 * event in the event store (created before CQRS) is imported through an ImportProduitCommand -> ProduitImportedEvent,
 * with its id, values, stock, categorie and dates unchanged. Once imported, the aggregate exists and the row is
 * skipped. Without it, a command on an old produit would answer 404 (no aggregate) and a replay would lose it.
 * Two instances starting together: the second import of the same id is refused by the event store (the aggregate
 * already exists) and only logged.
 */
@Component
@Log4j2
public class ProduitImporter {

	private final ProduitRepository produits;
	private final EventStore eventStore;
	private final CommandGateway commands;
	private final boolean enabled;

	public ProduitImporter(ProduitRepository produits, EventStore eventStore, CommandGateway commands,
						   @Value("${produit.cqrs.import-on-startup:true}") boolean enabled) {
		this.produits = produits;
		this.eventStore = eventStore;
		this.commands = commands;
		this.enabled = enabled;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void importOnStartup() {
		if (enabled) {
			importLegacyProduits();
		}
	}

	/** @return the number of produits imported by this run */
	public int importLegacyProduits() {
		int imported = 0;
		int alreadyEventSourced = 0;
		int failed = 0;
		for (Produit p : produits.findAll()) {
			if (eventStore.lastSequenceNumberFor(String.valueOf(p.getIdProduit())).isPresent()) {
				alreadyEventSourced++;
				continue;
			}
			try {
				commands.sendAndWait(toCommand(p));
				imported++;
				log.info("IMPORT produit {} ({}) -> ProduitImportedEvent", p.getIdProduit(), p.getCodeProduit());
			} catch (RuntimeException e) {
				failed++;
				log.warn("IMPORT produit {} not imported: {}", p.getIdProduit(), e.getMessage());
			}
		}
		log.info("IMPORT done: {} imported, {} already event-sourced, {} failed", imported, alreadyEventSourced, failed);
		return imported;
	}

	private static ImportProduitCommand toCommand(Produit p) {
		return new ImportProduitCommand(p.getIdProduit(), p.getCodeProduit(), p.getLibelleProduit(), p.getPrix(),
				p.getStock() == null ? null : p.getStock().getIdStock(),
				p.getCategorieProduit() == null ? null : p.getCategorieProduit().getIdCategorieProduit(),
				instant(p.getDateCreation()), instant(p.getDateDerniereModification()));
	}

	/** JPA returns java.sql.Date for DATE columns, whose toInstant() throws: go through the epoch millis. */
	static Instant instant(Date date) {
		return date == null ? null : Instant.ofEpochMilli(date.getTime());
	}
}
