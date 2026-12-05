package tn.esprit.rh.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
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
// Spring Boot tests replace the metrics export by a no-op one: bring the real Prometheus registry back (#51)
@AutoConfigureObservability(tracing = false)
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

	/** #51: Prometheus scrapes this endpoint (static target); the application tag identifies the service. */
	@Test
	void prometheusEndpointExposesTaggedMetrics() {
		rest.getForEntity("/actuator/health", String.class);
		ResponseEntity<String> response = rest.getForEntity("/actuator/prometheus", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody())
				.contains("jvm_memory_used_bytes{")
				.contains("application=\"config-server\"")
				// latency histogram (percentiles in Grafana), buckets from 5 ms
				.contains("http_server_requests_seconds_bucket{");
	}
}
