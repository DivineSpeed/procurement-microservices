package tn.esprit.rh.operateur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * operateur-service: operateurs, with its own database (operateur_db); passwords stored as BCrypt hashes.
 * Configuration from the Config Server (config-repo/operateur-service.yml), registered in Eureka.
 */
@SpringBootApplication
public class OperateurServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(OperateurServiceApplication.class, args);
	}
}
