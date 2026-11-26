package tn.esprit.rh.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the Config Server on the "native" backend (the real config-repo/ folder, no GitHub access needed)
 * and checks that it serves a service's configuration merged with the shared application.yml.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("native")
@TestPropertySource(properties = "spring.cloud.config.server.native.search-locations=file:../config-repo/")
class ConfigServerApplicationTest {

	@Autowired
	private TestRestTemplate rest;

	@Test
	void servesProduitServiceConfiguration() {
		ResponseEntity<String> response = rest.getForEntity("/produit-service/default", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		// Property sources: the service file and the shared file
		assertThat(response.getBody())
				.contains("produit-service.yml")
				.contains("application.yml")
				.contains("server.port");
	}

	@Test
	void healthIsUp() {
		ResponseEntity<String> response = rest.getForEntity("/actuator/health", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).contains("\"status\":\"UP\"");
	}
}
