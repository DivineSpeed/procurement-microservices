package tn.esprit.rh.facture.clients.resilience;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;
import tn.esprit.rh.facture.clients.FournisseurClient;
import tn.esprit.rh.facture.clients.dto.FournisseurDTO;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;

/** fournisseur-service behind Retry( CircuitBreaker( Feign ) ); same rules as {@link ProduitRemote}. */
@Component
@Log4j2
public class FournisseurRemote {

	public static final String INSTANCE = "fournisseurService";
	private static final String SERVICE = "fournisseur-service";

	private final FournisseurClient client;

	public FournisseurRemote(FournisseurClient client) {
		this.client = client;
	}

	@Retry(name = INSTANCE, fallbackMethod = "retrieveFournisseurFallback")
	@CircuitBreaker(name = INSTANCE)
	public FournisseurDTO retrieveFournisseur(Long fournisseurId) {
		return client.retrieveFournisseur(fournisseurId);
	}

	FournisseurDTO retrieveFournisseurFallback(Long fournisseurId, FeignException.NotFound e) {
		throw e;
	}

	FournisseurDTO retrieveFournisseurFallback(Long fournisseurId, Throwable t) {
		log.warn("{} unavailable for fournisseur id={}: {}", SERVICE, fournisseurId, t.toString());
		throw new DependencyUnavailableException(SERVICE, t);
	}
}
