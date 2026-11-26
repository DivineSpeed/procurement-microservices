package tn.esprit.rh.fournisseur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * fournisseur-service: fournisseurs (with their detail) and secteurs d'activite, with its own database (fournisseur_db).
 * Configuration from the Config Server (config-repo/fournisseur-service.yml), registered in Eureka.
 */
@SpringBootApplication
public class FournisseurServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(FournisseurServiceApplication.class, args);
	}
}
