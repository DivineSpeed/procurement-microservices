package tn.esprit.rh.facture;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * facture-service: factures, lignes de facture (DetailFacture) and reglements, with its own database (facture_db).
 * Produits, fournisseurs and operateurs live in other services: referenced here by id only, checked (and produits
 * priced) through OpenFeign clients (see util/FeignConfig and the clients package).
 * Configuration from the Config Server (config-repo/facture-service.yml), registered in Eureka.
 */
@SpringBootApplication
public class FactureServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(FactureServiceApplication.class, args);
	}
}
