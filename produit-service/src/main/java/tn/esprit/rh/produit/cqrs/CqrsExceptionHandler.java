package tn.esprit.rh.produit.cqrs;

import lombok.extern.log4j.Log4j2;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.common.AxonException;
import org.axonframework.queryhandling.QueryExecutionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.esprit.rh.produit.cqrs.api.ProduitError;
import tn.esprit.rh.produit.cqrs.command.ProduitCommandController;
import tn.esprit.rh.produit.cqrs.query.ProduitQueryController;

/**
 * HTTP answers of the CQRS produit endpoints when Axon reports a failure (RFC 7807 problem body, like the 429):
 * - a refused command carries a ProduitError code (CommandErrorInterceptor): NOT_FOUND / REFERENCE_NOT_FOUND -> 404,
 *   INVALID -> 400; no code (unexpected failure in the handler) -> 500;
 * - a query handler failure (e.g. database unreachable) -> 500, as before CQRS (failure scenario 5 expects it);
 * - any other Axon failure (Axon Server unreachable, no handler connected...) -> 503: the infrastructure is missing,
 *   the request itself may be fine.
 */
@RestControllerAdvice(assignableTypes = {ProduitCommandController.class, ProduitQueryController.class})
@Log4j2
public class CqrsExceptionHandler {

	@ExceptionHandler(CommandExecutionException.class)
	public ResponseEntity<ProblemDetail> commandRefused(CommandExecutionException e) {
		String code = e.getDetails().map(String::valueOf).orElse("");
		HttpStatus status;
		if (ProduitError.NOT_FOUND.name().equals(code) || ProduitError.REFERENCE_NOT_FOUND.name().equals(code)) {
			status = HttpStatus.NOT_FOUND;
		} else if (ProduitError.INVALID.name().equals(code)) {
			status = HttpStatus.BAD_REQUEST;
		} else {
			status = HttpStatus.INTERNAL_SERVER_ERROR;
			log.error("COMMAND failed without a ProduitError code", e);
		}
		return problem(status, e.getMessage(), code);
	}

	@ExceptionHandler(QueryExecutionException.class)
	public ResponseEntity<ProblemDetail> queryFailed(QueryExecutionException e) {
		log.error("QUERY failed: {}", e.getMessage());
		return problem(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), "");
	}

	@ExceptionHandler(AxonException.class)
	public ResponseEntity<ProblemDetail> axonUnavailable(AxonException e) {
		log.error("AXON unavailable: {}", e.getMessage());
		return problem(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), "");
	}

	private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail, String code) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
		if (!code.isEmpty()) {
			body.setProperty("code", code);
		}
		return ResponseEntity.status(status).body(body);
	}
}
