package tn.esprit.rh.produit.cqrs.command;

import org.axonframework.eventsourcing.AggregateDeletedException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.esprit.rh.produit.cqrs.api.*;

import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;

/**
 * The Produit aggregate with Axon's test fixture (no Spring, no database, no Axon Server):
 * GIVEN past events (the aggregate is rebuilt from them, as when loaded from the event store)
 * WHEN a command, EXPECT the events it applies, or the exception and no event.
 */
class ProduitAggregateTest {

	private static final Long ID = 7L;
	private static final ProduitCreatedEvent CREATED = new ProduitCreatedEvent(ID, "P-7", "Ecran", 300f);

	private FixtureConfiguration<ProduitAggregate> fixture;
	private final ProduitReferences references = mock(ProduitReferences.class);

	@BeforeEach
	void setUp() {
		fixture = new AggregateTestFixture<>(ProduitAggregate.class);
		// resolved by Axon as the extra parameter of the assign @CommandHandlers (a Spring bean in the application)
		fixture.registerInjectableResource(references);
	}

	private static org.hamcrest.Matcher<Object> refusedWith(ProduitError error) {
		return allOf(instanceOf(ProduitException.class), hasProperty("error", equalTo(error)));
	}

	@Test
	void createAppliesProduitCreated() {
		fixture.givenNoPriorActivity()
				.when(new CreateProduitCommand(ID, "P-7", "Ecran", 300f))
				.expectSuccessfulHandlerExecution()
				.expectEvents(CREATED);
	}

	@Test
	void createWithoutCodeIsRefused() {
		fixture.givenNoPriorActivity()
				.when(new CreateProduitCommand(ID, "  ", "Ecran", 300f))
				.expectException(refusedWith(ProduitError.INVALID))
				.expectExceptionMessage("codeProduit is required")
				.expectNoEvents();
	}

	@ParameterizedTest
	@ValueSource(floats = {0f, -5f, Float.NaN})
	void createWithoutAPositivePriceIsRefused(float prix) {
		fixture.givenNoPriorActivity()
				.when(new CreateProduitCommand(ID, "P-7", "Ecran", prix))
				.expectException(refusedWith(ProduitError.INVALID))
				.expectNoEvents();
	}

	@Test
	void updateOfAnExistingProduitAppliesProduitUpdated() {
		fixture.given(CREATED)
				.when(new UpdateProduitCommand(ID, "P-7", "Ecran 27 pouces", 350f))
				.expectEvents(new ProduitUpdatedEvent(ID, "P-7", "Ecran 27 pouces", 350f));
	}

	@Test
	void updateBreakingARuleIsRefused() {
		fixture.given(CREATED)
				.when(new UpdateProduitCommand(ID, "P-7", "Ecran", 0f))
				.expectException(refusedWith(ProduitError.INVALID))
				.expectNoEvents();
	}

	@Test
	void commandOnAnUnknownProduitIsRefused() {
		// no event for this id in the event store: the aggregate cannot be loaded (-> 404 for the API)
		fixture.givenNoPriorActivity()
				.when(new UpdateProduitCommand(ID, "P-7", "Ecran", 10f))
				.expectException(AggregateNotFoundException.class);
	}

	@Test
	void deleteAppliesProduitDeletedAndMarksTheAggregateDeleted() {
		fixture.given(CREATED)
				.when(new DeleteProduitCommand(ID))
				.expectEvents(new ProduitDeletedEvent(ID))
				.expectMarkedDeleted();
	}

	@Test
	void nothingIsAcceptedAfterDelete() {
		fixture.given(CREATED, new ProduitDeletedEvent(ID))
				.when(new UpdateProduitCommand(ID, "P-7", "Ecran", 10f))
				.expectException(AggregateDeletedException.class)
				.expectNoEvents();
	}

	@Test
	void assignToAnExistingStockAppliesTheEvent() {
		fixture.given(CREATED)
				.when(new AssignProduitToStockCommand(ID, 3L))
				.expectEvents(new ProduitAssignedToStockEvent(ID, 3L));
		verify(references).requireStock(3L);
	}

	@Test
	void assignToAMissingStockIsRefused() {
		doThrow(new ProduitException(ProduitError.REFERENCE_NOT_FOUND, "Stock 9 not found"))
				.when(references).requireStock(9L);

		fixture.given(CREATED)
				.when(new AssignProduitToStockCommand(ID, 9L))
				.expectException(refusedWith(ProduitError.REFERENCE_NOT_FOUND))
				.expectNoEvents();
	}

	@Test
	void assignToAnExistingCategorieAppliesTheEvent() {
		fixture.given(CREATED)
				.when(new AssignProduitToCategorieCommand(ID, 2L))
				.expectEvents(new ProduitAssignedToCategorieEvent(ID, 2L));
		verify(references).requireCategorie(2L);
	}

	@Test
	void assignToAMissingCategorieIsRefused() {
		doThrow(new ProduitException(ProduitError.REFERENCE_NOT_FOUND, "CategorieProduit 9 not found"))
				.when(references).requireCategorie(9L);

		fixture.given(CREATED)
				.when(new AssignProduitToCategorieCommand(ID, 9L))
				.expectException(refusedWith(ProduitError.REFERENCE_NOT_FOUND))
				.expectNoEvents();
	}

	@Test
	void importRecordsAProduitFromBeforeCqrsAsItWas() {
		// prix 0, no dates: accepted, it is a fact of the past (the rules apply to the commands that follow)
		Instant created = Instant.parse("2026-11-26T00:00:00Z");
		fixture.givenNoPriorActivity()
				.when(new ImportProduitCommand(ID, "OLD-7", "Ancien", 0f, 3L, null, created, null))
				.expectEvents(new ProduitImportedEvent(ID, "OLD-7", "Ancien", 0f, 3L, null, created, null));
	}

	@Test
	void anImportedProduitAcceptsCommands() {
		fixture.given(new ProduitImportedEvent(ID, "OLD-7", "Ancien", 0f, null, null, null, null))
				.when(new UpdateProduitCommand(ID, "OLD-7", "Ancien", 25f))
				.expectEvents(new ProduitUpdatedEvent(ID, "OLD-7", "Ancien", 25f));
	}
}
