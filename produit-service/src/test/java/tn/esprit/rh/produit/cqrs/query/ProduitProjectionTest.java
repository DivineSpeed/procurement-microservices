package tn.esprit.rh.produit.cqrs.query;

import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.rh.produit.cqrs.api.*;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.ProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * The projection on a real JPA layer (H2): each event's effect on the read model, the dates taken from the event
 * timestamps, the links kept by a modify (what the monolith's UpdatePathIntegrationTest checked), the replay reset,
 * the query handlers, and the change pushed to the read-your-writes subscribers. Handlers are called directly with
 * the values Axon would resolve (@Timestamp, correlationId metadata).
 */
@DataJpaTest
@Import(ProduitProjection.class)
@TestPropertySource(properties = {
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ProduitProjectionTest {

	private static final Instant T1 = Instant.parse("2026-12-08T09:00:00Z");
	private static final Instant T2 = Instant.parse("2026-12-08T10:30:00Z");

	@Autowired
	private ProduitProjection projection;
	@Autowired
	private ProduitRepository produits;
	@Autowired
	private StockRepository stocks;
	@Autowired
	private CategorieProduitRepository categories;
	@MockitoBean
	private QueryUpdateEmitter updates;

	private Stock stock;
	private CategorieProduit categorie;

	@BeforeEach
	void referenceData() {
		stock = stocks.save(new Stock("Depot central", 100, 10));
		categorie = new CategorieProduit();
		categorie.setCodeCategorie("C1");
		categorie.setLibelleCategorie("Informatique");
		categorie = categories.save(categorie);
	}

	private Produit row(long id) {
		return produits.findById(id).orElseThrow(() -> new AssertionError("produit " + id + " not in the read model"));
	}

	private ProduitChange lastChange() {
		ArgumentCaptor<Object> change = ArgumentCaptor.forClass(Object.class);
		verify(updates, atLeastOnce()).emit(eq(WatchProduitQuery.class), any(), change.capture());
		List<Object> all = change.getAllValues();
		return (ProduitChange) all.get(all.size() - 1);
	}

	@Test
	void createdEventInsertsTheRowWithTheEventTimeAsDates() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");

		Produit p = row(7L);
		assertEquals("P-7", p.getCodeProduit());
		assertEquals("Ecran", p.getLibelleProduit());
		assertEquals(300f, p.getPrix(), 0.001f);
		assertEquals(Date.from(T1), p.getDateCreation());
		assertEquals(Date.from(T1), p.getDateDerniereModification());
	}

	@Test
	void everyChangeIsPushedToTheWaitingCommandWithItsCorrelationId() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");

		ProduitChange change = lastChange();
		assertEquals(7L, change.idProduit());
		assertEquals("cmd-1", change.correlationId());
		assertEquals("P-7", change.produit().getCodeProduit());
	}

	@Test
	void updatedEventChangesTheValuesAndKeepsStockCategorieAndCreationDate() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");
		projection.on(new ProduitAssignedToStockEvent(7L, stock.getIdStock()), "cmd-2");
		projection.on(new ProduitAssignedToCategorieEvent(7L, categorie.getIdCategorieProduit()), "cmd-3");

		projection.on(new ProduitUpdatedEvent(7L, "P-7", "Ecran 27 pouces", 350f), T2, "cmd-4");

		Produit p = row(7L);
		assertEquals("Ecran 27 pouces", p.getLibelleProduit());
		assertEquals(350f, p.getPrix(), 0.001f);
		assertEquals(stock.getIdStock(), p.getStock().getIdStock(), "stock link must survive the update");
		assertEquals(categorie.getIdCategorieProduit(), p.getCategorieProduit().getIdCategorieProduit(),
				"categorie link must survive the update");
		assertEquals(Date.from(T1), p.getDateCreation(), "creation date kept");
		assertEquals(Date.from(T2), p.getDateDerniereModification());
	}

	@Test
	void deletedEventRemovesTheRowAndPushesAnEmptyChange() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");

		projection.on(new ProduitDeletedEvent(7L), "cmd-2");

		assertTrue(produits.findById(7L).isEmpty());
		assertNull(lastChange().produit());
		assertEquals("cmd-2", lastChange().correlationId());
	}

	@Test
	void importedEventKeepsTheOriginalValuesLinksAndDates() {
		Instant created = Instant.parse("2026-11-26T00:00:00Z");

		projection.on(new ProduitImportedEvent(3L, "OLD-3", "Ancien", 0f, stock.getIdStock(),
				categorie.getIdCategorieProduit(), created, null), "import-1");

		Produit p = row(3L);
		assertEquals("OLD-3", p.getCodeProduit());
		assertEquals(0f, p.getPrix(), 0.001f);
		assertEquals(stock.getIdStock(), p.getStock().getIdStock());
		assertEquals(categorie.getIdCategorieProduit(), p.getCategorieProduit().getIdCategorieProduit());
		assertEquals(Date.from(created), p.getDateCreation());
		assertNull(p.getDateDerniereModification(), "a null date of the old row stays null");
	}

	@Test
	void anEventForAProduitMissingFromTheReadModelIsSkipped() {
		projection.on(new ProduitUpdatedEvent(99L, "P-99", "X", 1f), T2, "cmd-1");

		assertTrue(produits.findById(99L).isEmpty(), "no row invented");
	}

	@Test
	void aStockDeletedSinceTheEventLeavesTheProduitWithoutStock() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");

		projection.on(new ProduitAssignedToStockEvent(7L, 12345L), "cmd-2");

		assertNull(row(7L).getStock());
	}

	@Test
	void resetEmptiesTheReadModelOnlyForAReplay() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");
		projection.on(new ProduitCreatedEvent(8L, "P-8", "Souris", 20f), T1, "cmd-2");

		projection.reset();

		assertEquals(0, produits.count());
		assertTrue(stocks.existsById(stock.getIdStock()), "stocks are not a projection: untouched");
	}

	@Test
	void queryHandlersAnswerFromTheReadModel() {
		projection.on(new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f), T1, "cmd-1");
		projection.on(new ProduitCreatedEvent(8L, "P-8", "Souris", 20f), T1, "cmd-2");

		List<ProduitDTO> all = projection.handle(new FindAllProduitsQuery());
		assertEquals(List.of(7L, 8L), all.stream().map(ProduitDTO::getIdProduit).sorted().toList());
		assertEquals("Souris", projection.handle(new FindProduitByIdQuery(8L)).orElseThrow().getLibelleProduit());
		assertTrue(projection.handle(new FindProduitByIdQuery(99L)).isEmpty(), "unknown -> empty -> 404");

		ProduitChange current = projection.handle(new WatchProduitQuery(7L));
		assertNull(current.correlationId(), "initial answer: current state, caused by no command");
		assertEquals("P-7", current.produit().getCodeProduit());
	}
}
