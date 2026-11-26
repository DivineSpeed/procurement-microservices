package tn.esprit.rh.facture.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.rh.facture.clients.dto.OperateurDTO;

/** Declarative REST client of operateur-service (resolved through Eureka). Missing operateur -> 404. */
@FeignClient(name = "operateur-service", path = "/operateur")
public interface OperateurClient {

	@GetMapping("/retrieve-operateur/{operateur-id}")
	OperateurDTO retrieveOperateur(@PathVariable("operateur-id") Long operateurId);
}
