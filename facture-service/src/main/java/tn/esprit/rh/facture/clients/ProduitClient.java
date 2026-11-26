package tn.esprit.rh.facture.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.rh.facture.clients.dto.ProduitDTO;

/**
 * Declarative REST client of produit-service. "produit-service" is the Eureka service name (no host, no port):
 * Spring Cloud LoadBalancer picks one of its registered instances for each call.
 * Missing produit -> produit-service answers 404 -> Feign throws FeignException.NotFound.
 */
@FeignClient(name = "produit-service", path = "/produit")
public interface ProduitClient {

	@GetMapping("/retrieve-produit/{produit-id}")
	ProduitDTO retrieveProduit(@PathVariable("produit-id") Long produitId);
}
