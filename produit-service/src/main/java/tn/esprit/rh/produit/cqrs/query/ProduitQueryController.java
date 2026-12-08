package tn.esprit.rh.produit.cqrs.query;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.produit.controllers.RestPreconditions;
import tn.esprit.rh.produit.controllers.TooManyRequestsHandler;
import tn.esprit.rh.produit.cqrs.api.FindAllProduitsQuery;
import tn.esprit.rh.produit.cqrs.api.FindProduitByIdQuery;
import tn.esprit.rh.produit.dto.ProduitDTO;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * CQRS, query side of the produit REST API (same paths as before CQRS): every read is a query sent through Axon's
 * QueryGateway to ProduitProjection's @QueryHandler, answered from the read model.
 * axon.axonserver.shortcut-queries-to-local-handlers: the local handler answers without a round trip through Axon
 * Server, so reads (facture-service's price lookups included) keep working while Axon Server is down.
 */
@RestController
// same Rate Limiter as every business endpoint of the service (#36)
@RateLimiter(name = TooManyRequestsHandler.INSTANCE)
@Tag(name = "Produits - requetes (CQRS)")
@RequestMapping("/produit")
public class ProduitQueryController {

	private final QueryGateway queries;
	private final Duration timeout;

	public ProduitQueryController(QueryGateway queries,
								  @Value("${produit.cqrs.query-timeout:5s}") Duration timeout) {
		this.queries = queries;
		this.timeout = timeout;
	}

	// http://localhost:8091/produit/retrieve-all-produits
	@Operation(summary = "FindAllProduitsQuery")
	@GetMapping("/retrieve-all-produits")
	public List<ProduitDTO> getProduits() {
		return await(queries.query(new FindAllProduitsQuery(), ResponseTypes.multipleInstancesOf(ProduitDTO.class)));
	}

	// http://localhost:8091/produit/retrieve-produit/8
	// 404 when it does not exist: facture-service relies on it through Feign to price invoice lines.
	@Operation(summary = "FindProduitByIdQuery (404 when unknown)")
	@GetMapping("/retrieve-produit/{produit-id}")
	public ProduitDTO retrieveProduit(@PathVariable("produit-id") Long produitId) {
		Optional<ProduitDTO> produit = await(queries.query(new FindProduitByIdQuery(produitId),
				ResponseTypes.optionalInstanceOf(ProduitDTO.class)));
		return RestPreconditions.requireFound(produit.orElse(null), "Produit", produitId);
	}

	private <T> T await(CompletableFuture<T> answer) {
		try {
			return answer.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof RuntimeException runtime) {
				throw runtime;      // QueryExecutionException (e.g. database unreachable): 500, see CqrsExceptionHandler
			}
			throw new CompletionException(e.getCause());
		} catch (TimeoutException e) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "no answer to the query within " + timeout);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new CompletionException(e);
		}
	}
}
