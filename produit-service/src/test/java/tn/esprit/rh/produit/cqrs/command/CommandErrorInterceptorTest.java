package tn.esprit.rh.produit.cqrs.command;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.CommandMessage;
import org.axonframework.commandhandling.GenericCommandMessage;
import org.axonframework.eventsourcing.AggregateDeletedException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.messaging.unitofwork.DefaultUnitOfWork;
import org.junit.jupiter.api.Test;
import tn.esprit.rh.produit.cqrs.api.DeleteProduitCommand;
import tn.esprit.rh.produit.cqrs.api.ProduitError;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** A refused command leaves the handler as a CommandExecutionException carrying a ProduitError code (its "details",
 *  the part that crosses Axon Server), whatever the cause: a business rule, an unknown or a deleted aggregate. */
class CommandErrorInterceptorTest {

	private final CommandErrorInterceptor interceptor = new CommandErrorInterceptor();
	private final CommandMessage<Object> command = GenericCommandMessage.asCommandMessage(new DeleteProduitCommand(7L));
	private final DefaultUnitOfWork<CommandMessage<?>> unitOfWork = new DefaultUnitOfWork<>(command);

	private CommandExecutionException refused(Exception cause) {
		return assertThrows(CommandExecutionException.class,
				() -> interceptor.handle(unitOfWork, () -> { throw cause; }));
	}

	@Test
	void businessRuleBecomesItsCode() {
		CommandExecutionException e = refused(new ProduitException(ProduitError.INVALID, "prix must be > 0 (was 0.0)"));

		assertEquals(Optional.of("INVALID"), e.getDetails());
		assertEquals("prix must be > 0 (was 0.0)", e.getMessage());
	}

	@Test
	void unknownAggregateIsNotFound() {
		CommandExecutionException e = refused(new AggregateNotFoundException("7", "no events"));

		assertEquals(Optional.of("NOT_FOUND"), e.getDetails());
		assertEquals("Produit 7 not found", e.getMessage());
	}

	@Test
	void deletedAggregateIsNotFoundToo() {
		CommandExecutionException e = refused(new AggregateDeletedException("7", "deleted"));

		assertEquals(Optional.of("NOT_FOUND"), e.getDetails());
	}

	@Test
	void anAcceptedCommandPassesThrough() throws Exception {
		assertEquals("7", interceptor.handle(unitOfWork, () -> "7"));
	}
}
