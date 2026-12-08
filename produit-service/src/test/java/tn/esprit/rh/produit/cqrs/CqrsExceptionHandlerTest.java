package tn.esprit.rh.produit.cqrs;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

/** HTTP status of each CQRS failure: the codes of refused commands, query failures, Axon infrastructure missing. */
class CqrsExceptionHandlerTest {

	private final CqrsExceptionHandler handler = new CqrsExceptionHandler();

	private static void assertProblem(ResponseEntity<ProblemDetail> answer, HttpStatus status, String code) {
		assertEquals(status, answer.getStatusCode());
		assertEquals(status.value(), answer.getBody().getStatus());
		if (code == null) {
			assertTrue(answer.getBody().getProperties() == null || !answer.getBody().getProperties().containsKey("code"));
		} else {
			assertEquals(code, answer.getBody().getProperties().get("code"));
		}
	}

	@Test
	void refusedCommandsAnswerTheStatusOfTheirCode() {
		assertProblem(handler.commandRefused(new CommandExecutionException("Produit 9 not found", null, "NOT_FOUND")),
				HttpStatus.NOT_FOUND, "NOT_FOUND");
		assertProblem(handler.commandRefused(new CommandExecutionException("Stock 9 not found", null, "REFERENCE_NOT_FOUND")),
				HttpStatus.NOT_FOUND, "REFERENCE_NOT_FOUND");
		assertProblem(handler.commandRefused(new CommandExecutionException("prix must be > 0", null, "INVALID")),
				HttpStatus.BAD_REQUEST, "INVALID");
	}

	@Test
	void aCommandFailureWithoutCodeIsA500() {
		assertProblem(handler.commandRefused(new CommandExecutionException("boom", new IllegalStateException())),
				HttpStatus.INTERNAL_SERVER_ERROR, null);
	}

	@Test
	void aQueryFailureIsA500AsBeforeCqrs() {
		// failure scenario 5 (database unreachable) expects produit-service to answer an error >= 500
		assertProblem(handler.queryFailed(new QueryExecutionException("connection refused", new RuntimeException())),
				HttpStatus.INTERNAL_SERVER_ERROR, null);
	}

	@Test
	void missingAxonInfrastructureIsA503() {
		assertProblem(handler.axonUnavailable(new NoHandlerForCommandException("no handler for CreateProduitCommand")),
				HttpStatus.SERVICE_UNAVAILABLE, null);
	}
}
