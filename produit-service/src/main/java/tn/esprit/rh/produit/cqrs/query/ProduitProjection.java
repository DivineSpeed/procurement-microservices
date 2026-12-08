package tn.esprit.rh.produit.cqrs.query;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.ResetHandler;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.messaging.annotation.MetaDataValue;
import org.axonframework.queryhandling.QueryHandler;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import tn.esprit.rh.produit.cqrs.api.*;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.dto.mapper.ProduitMapper;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.ProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * CQRS, query side: the PROJECTION that builds the read model (produit table of produit_db, MySQL) from the events,
 * and answers the queries from it (TP5's "Projecteur avec @QueryHandler").
 * - @EventHandler: one method per event, run by the tracking event processor "produit-projection" (asynchronous,
 *   its position in the event stream = tracking tokens in produit_db's token_entry; 2 segments, one per instance).
 *   Each change is pushed to the WatchProduitQuery subscribers (read-your-writes of the command endpoints).
 * - @QueryHandler: answers FindAllProduitsQuery / FindProduitByIdQuery / WatchProduitQuery from the read model.
 * - @ResetHandler: before a replay, the read model is emptied; replaying every event rebuilds it.
 * Dates: an event's own timestamp (when it happened) gives dateCreation / dateDerniereModification.
 */
@Component
@ProcessingGroup(ProduitProjection.PROCESSING_GROUP)
@RequiredArgsConstructor
@Log4j2
public class ProduitProjection {

	public static final String PROCESSING_GROUP = "produit-projection";
	/** event metadata set by Axon (MessageOriginProvider): id of the command whose handling produced the event */
	static final String CORRELATION_ID = "correlationId";

	private final ProduitRepository produits;
	private final StockRepository stocks;
	private final CategorieProduitRepository categories;
	private final QueryUpdateEmitter updates;

	// ---------------------------------------------------------------- events -> read model

	@EventHandler
	public void on(ProduitCreatedEvent event, @Timestamp Instant at,
				   @MetaDataValue(CORRELATION_ID) String correlationId) {
		Produit produit = new Produit();
		produit.setIdProduit(event.idProduit());
		produit.setCodeProduit(event.codeProduit());
		produit.setLibelleProduit(event.libelleProduit());
		produit.setPrix(event.prix());
		produit.setDateCreation(Date.from(at));
		produit.setDateDerniereModification(Date.from(at));
		produits.save(produit);
		log.info("PROJECTION produit {} created ({})", event.idProduit(), event.codeProduit());
		changed(event.idProduit(), correlationId);
	}

	@EventHandler
	public void on(ProduitImportedEvent event, @MetaDataValue(CORRELATION_ID) String correlationId) {
		Produit produit = new Produit();
		produit.setIdProduit(event.idProduit());
		produit.setCodeProduit(event.codeProduit());
		produit.setLibelleProduit(event.libelleProduit());
		produit.setPrix(event.prix());
		produit.setStock(stock(event.idStock()));
		produit.setCategorieProduit(categorie(event.idCategorieProduit()));
		produit.setDateCreation(date(event.dateCreation()));
		produit.setDateDerniereModification(date(event.dateDerniereModification()));
		produits.save(produit);
		log.info("PROJECTION produit {} imported ({})", event.idProduit(), event.codeProduit());
		changed(event.idProduit(), correlationId);
	}

	/** Only the 3 values change: stock, categorie and dateCreation are kept (as the monolith's modify did). */
	@EventHandler
	public void on(ProduitUpdatedEvent event, @Timestamp Instant at,
				   @MetaDataValue(CORRELATION_ID) String correlationId) {
		produits.findById(event.idProduit()).ifPresentOrElse(produit -> {
			produit.setCodeProduit(event.codeProduit());
			produit.setLibelleProduit(event.libelleProduit());
			produit.setPrix(event.prix());
			produit.setDateDerniereModification(Date.from(at));
			produits.save(produit);
			log.info("PROJECTION produit {} updated", event.idProduit());
		}, () -> missing(event));
		changed(event.idProduit(), correlationId);
	}

	@EventHandler
	public void on(ProduitAssignedToStockEvent event, @MetaDataValue(CORRELATION_ID) String correlationId) {
		produits.findById(event.idProduit()).ifPresentOrElse(produit -> {
			produit.setStock(stock(event.idStock()));
			produits.save(produit);
			log.info("PROJECTION produit {} -> stock {}", event.idProduit(), event.idStock());
		}, () -> missing(event));
		changed(event.idProduit(), correlationId);
	}

	@EventHandler
	public void on(ProduitAssignedToCategorieEvent event, @MetaDataValue(CORRELATION_ID) String correlationId) {
		produits.findById(event.idProduit()).ifPresentOrElse(produit -> {
			produit.setCategorieProduit(categorie(event.idCategorieProduit()));
			produits.save(produit);
			log.info("PROJECTION produit {} -> categorie {}", event.idProduit(), event.idCategorieProduit());
		}, () -> missing(event));
		changed(event.idProduit(), correlationId);
	}

	@EventHandler
	public void on(ProduitDeletedEvent event, @MetaDataValue(CORRELATION_ID) String correlationId) {
		produits.deleteById(event.idProduit());
		log.info("PROJECTION produit {} deleted", event.idProduit());
		changed(event.idProduit(), correlationId);
	}

	/** Replay (event processor reset): the read model is rebuilt from the first event, so it starts empty.
	 *  Stock and CategorieProduit are not projections: untouched. */
	@ResetHandler
	public void reset() {
		long rows = produits.count();
		produits.deleteAllInBatch();
		log.warn("PROJECTION reset: {} produit row(s) deleted, the replay rebuilds them from the events", rows);
	}

	// ---------------------------------------------------------------- queries

	@QueryHandler
	public List<ProduitDTO> handle(FindAllProduitsQuery query) {
		return produits.findAll().stream().map(ProduitMapper::toDTO).toList();
	}

	@QueryHandler
	public Optional<ProduitDTO> handle(FindProduitByIdQuery query) {
		return produits.findById(query.idProduit()).map(ProduitMapper::toDTO);
	}

	/** Initial answer of the read-your-writes subscription: the current state (no correlation id). */
	@QueryHandler
	public ProduitChange handle(WatchProduitQuery query) {
		return new ProduitChange(query.idProduit(), null, current(query.idProduit()));
	}

	// ---------------------------------------------------------------- helpers

	/** Pushes the produit's new state to its WatchProduitQuery subscribers. Axon sends it once the event's
	 *  transaction is committed: a subscriber that then reads the read model sees the change. */
	private void changed(Long idProduit, String correlationId) {
		ProduitChange change = new ProduitChange(idProduit, correlationId, current(idProduit));
		updates.emit(WatchProduitQuery.class, query -> idProduit.equals(query.idProduit()), change);
	}

	private ProduitDTO current(Long idProduit) {
		return produits.findById(idProduit).map(ProduitMapper::toDTO).orElse(null);
	}

	/** A stock deleted since the event (Stock is plain CRUD): the produit is left without a stock. */
	private Stock stock(Long idStock) {
		if (idStock == null) {
			return null;
		}
		return stocks.findById(idStock).orElseGet(() -> {
			log.warn("PROJECTION stock {} no longer exists: produit left without stock", idStock);
			return null;
		});
	}

	private CategorieProduit categorie(Long idCategorieProduit) {
		if (idCategorieProduit == null) {
			return null;
		}
		return categories.findById(idCategorieProduit).orElseGet(() -> {
			log.warn("PROJECTION categorie {} no longer exists: produit left without categorie", idCategorieProduit);
			return null;
		});
	}

	private static Date date(Instant instant) {
		return instant == null ? null : Date.from(instant);
	}

	private static void missing(Object event) {
		log.warn("PROJECTION {}: produit not in the read model, event skipped", event);
	}
}
