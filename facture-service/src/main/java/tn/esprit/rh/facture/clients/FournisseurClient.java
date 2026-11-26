package tn.esprit.rh.facture.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.rh.facture.clients.dto.FournisseurDTO;

/** Declarative REST client of fournisseur-service (resolved through Eureka). Missing fournisseur -> 404. */
@FeignClient(name = "fournisseur-service", path = "/fournisseur")
public interface FournisseurClient {

	@GetMapping("/retrieve-fournisseur/{fournisseur-id}")
	FournisseurDTO retrieveFournisseur(@PathVariable("fournisseur-id") Long fournisseurId);
}
