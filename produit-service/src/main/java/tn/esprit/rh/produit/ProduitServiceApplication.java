package tn.esprit.rh.produit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * produit-service: produits, stocks and categories de produits, with its own database (produit_db).
 * Configuration from the Config Server (config-repo/produit-service.yml), registered in Eureka.
 */
@SpringBootApplication
public class ProduitServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(ProduitServiceApplication.class, args);
	}
}
