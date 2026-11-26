package tn.esprit.rh.facture.clients.resilience;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;
import tn.esprit.rh.facture.clients.ProduitClient;
import tn.esprit.rh.facture.clients.dto.ProduitDTO;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;

/**
 * The resilient way to call produit-service: the Feign client wrapped in Resilience4j.
 * Order (Resilience4j's default aspect order): Retry( CircuitBreaker( Feign call ) ):
 *  - every attempt goes through the Circuit Breaker, which counts it; when the circuit is open, the call is not
 *    even attempted (CallNotPermittedException, immediate);
 *  - the fallback is on the OUTER layer (Retry), so it runs once, after the last attempt. (On the inner Circuit
 *    Breaker it would turn every failed attempt into a "success" and the Retry would never retry.)
 * Settings: resilience4j.*.instances.produitService in config-repo/facture-service.yml.
 */
@Component
@Log4j2
public class ProduitRemote {

	public static final String INSTANCE = "produitService";
	private static final String SERVICE = "produit-service";

	private final ProduitClient client;

	public ProduitRemote(ProduitClient client) {
		this.client = client;
	}

	@Retry(name = INSTANCE, fallbackMethod = "retrieveProduitFallback")
	@CircuitBreaker(name = INSTANCE)
	public ProduitDTO retrieveProduit(Long produitId) {
		return client.retrieveProduit(produitId);
	}

	/** 404: the produit does not exist; not a failure of produit-service, passed on unchanged (-> our 404). */
	ProduitDTO retrieveProduitFallback(Long produitId, FeignException.NotFound e) {
		throw e;
	}

	/** Anything else (down, timeout, 5xx, circuit open), after the retries: produit-service is unavailable. */
	ProduitDTO retrieveProduitFallback(Long produitId, Throwable t) {
		log.warn("{} unavailable for produit id={}: {}", SERVICE, produitId, t.toString());
		throw new DependencyUnavailableException(SERVICE, t);
	}
}
