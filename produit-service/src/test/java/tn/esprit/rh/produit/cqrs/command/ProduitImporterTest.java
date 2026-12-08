package tn.esprit.rh.produit.cqrs.command;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.produit.cqrs.api.ImportProduitCommand;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.ProduitRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Migration of the produits created before CQRS into the event store: only rows without events, values kept. */
@ExtendWith(MockitoExtension.class)
class ProduitImporterTest {

	@Mock
	private ProduitRepository produits;
	@Mock
	private EventStore eventStore;
	@Mock
	private CommandGateway commands;

	private ProduitImporter importer(boolean enabled) {
		return new ProduitImporter(produits, eventStore, commands, enabled);
	}

	private static Produit legacy(long id) {
		Produit p = new Produit();
		p.setIdProduit(id);
		p.setCodeProduit("P-" + id);
		p.setLibelleProduit("Clavier");
		p.setPrix(45.5f);
		return p;
	}

	@Test
	void aRowWithoutEventsIsImportedWithItsValuesLinksAndDates() {
		Produit p = legacy(1L);
		Stock stock = new Stock();
		stock.setIdStock(3L);
		CategorieProduit categorie = new CategorieProduit();
		categorie.setIdCategorieProduit(2L);
		p.setStock(stock);
		p.setCategorieProduit(categorie);
		// what JPA really returns for a DATE column: java.sql.Date, whose toInstant() throws
		java.sql.Date day = java.sql.Date.valueOf("2026-11-26");
		p.setDateCreation(day);
		when(produits.findAll()).thenReturn(List.of(p));
		when(eventStore.lastSequenceNumberFor("1")).thenReturn(Optional.empty());

		assertEquals(1, importer(true).importLegacyProduits());

		verify(commands).sendAndWait(new ImportProduitCommand(1L, "P-1", "Clavier", 45.5f, 3L, 2L,
				Instant.ofEpochMilli(day.getTime()), null));
	}

	@Test
	void aRowAlreadyEventSourcedIsSkipped() {
		when(produits.findAll()).thenReturn(List.of(legacy(1L)));
		when(eventStore.lastSequenceNumberFor("1")).thenReturn(Optional.of(4L));

		assertEquals(0, importer(true).importLegacyProduits());

		verifyNoInteractions(commands);
	}

	@Test
	void aFailedImportIsLoggedAndTheNextRowsStillImported() {
		// e.g. the other instance imported the same produit a moment earlier: the event store refuses the duplicate
		when(produits.findAll()).thenReturn(List.of(legacy(1L), legacy(2L)));
		when(eventStore.lastSequenceNumberFor(any())).thenReturn(Optional.empty());
		when(commands.sendAndWait(any(ImportProduitCommand.class)))
				.thenThrow(new IllegalStateException("aggregate 1 already exists"))
				.thenReturn("2");

		assertEquals(1, importer(true).importLegacyProduits());

		verify(commands, times(2)).sendAndWait(any(ImportProduitCommand.class));
	}

	@Test
	void disabledImporterDoesNothingAtStartup() {
		importer(false).importOnStartup();

		verifyNoInteractions(produits, eventStore, commands);
	}
}
