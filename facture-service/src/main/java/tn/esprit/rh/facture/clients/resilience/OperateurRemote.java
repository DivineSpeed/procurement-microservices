package tn.esprit.rh.facture.clients.resilience;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;
import tn.esprit.rh.facture.clients.OperateurClient;
import tn.esprit.rh.facture.clients.dto.OperateurDTO;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;

/** operateur-service behind Retry( CircuitBreaker( Feign ) ); same rules as {@link ProduitRemote}. */
@Component
@Log4j2
public class OperateurRemote {

	public static final String INSTANCE = "operateurService";
	private static final String SERVICE = "operateur-service";

	private final OperateurClient client;

	public OperateurRemote(OperateurClient client) {
		this.client = client;
	}

	@Retry(name = INSTANCE, fallbackMethod = "retrieveOperateurFallback")
	@CircuitBreaker(name = INSTANCE)
	public OperateurDTO retrieveOperateur(Long operateurId) {
		return client.retrieveOperateur(operateurId);
	}

	OperateurDTO retrieveOperateurFallback(Long operateurId, FeignException.NotFound e) {
		throw e;
	}

	OperateurDTO retrieveOperateurFallback(Long operateurId, Throwable t) {
		log.warn("{} unavailable for operateur id={}: {}", SERVICE, operateurId, t.toString());
		throw new DependencyUnavailableException(SERVICE, t);
	}
}
