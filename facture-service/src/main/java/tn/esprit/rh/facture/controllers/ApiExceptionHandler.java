package tn.esprit.rh.facture.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.esprit.rh.facture.exceptions.BadRequestException;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.exceptions.NotFoundException;

/**
 * #71: facture-service's own business errors as RFC 7807 problem bodies WITH their message, so the front (the new
 * invoice form) can say why: "fournisseurId is required", "Produit 42 not found", "produit-service unavailable".
 * <p>
 * Without it these {@code @ResponseStatus} exceptions get Spring Boot's default error body, whose message is hidden
 * ({@code server.error.include-message: never}). Showing every message instead ({@code always}) would also expose the
 * messages of unexpected 500s (JPA, SQL): only these three exceptions, whose messages are written for the client, are
 * handled here. Same statuses as before (400, 404, 503).
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(BadRequestException.class)
	public ProblemDetail badRequest(BadRequestException e) {
		return problem(HttpStatus.BAD_REQUEST, "Invalid invoice", e.getMessage());
	}

	@ExceptionHandler(NotFoundException.class)
	public ProblemDetail notFound(NotFoundException e) {
		return problem(HttpStatus.NOT_FOUND, "Reference not found", e.getMessage());
	}

	@ExceptionHandler(DependencyUnavailableException.class)
	public ProblemDetail unavailable(DependencyUnavailableException e) {
		ProblemDetail problem = problem(HttpStatus.SERVICE_UNAVAILABLE, "Dependency unavailable", e.getMessage());
		problem.setProperty("service", e.getService());
		return problem;
	}

	private static ProblemDetail problem(HttpStatus status, String title, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setTitle(title);
		return problem;
	}
}
