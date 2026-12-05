package tn.esprit.rh.eurekaserver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the Eureka Server on a random port and checks the dashboard and the registry API.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// Spring Boot tests replace the metrics export by a no-op one: bring the real Prometheus registry back (#51)
@AutoConfigureObservability(tracing = false)
class EurekaServerApplicationTest {

	@Autowired
	private TestRestTemplate rest;

	@Test
	void dashboardIsServed() {
		ResponseEntity<String> response = rest.getForEntity("/", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).contains("Eureka");
	}

	@Test
	void registryApiAnswers() {
		ResponseEntity<String> response = rest.getForEntity("/eureka/apps", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).contains("applications");
	}

	/** #51: Prometheus scrapes this endpoint (static target); the application tag identifies the service. */
	@Test
	void prometheusEndpointExposesTaggedMetrics() {
		rest.getForEntity("/actuator/health", String.class);
		ResponseEntity<String> response = rest.getForEntity("/actuator/prometheus", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody())
				.contains("jvm_memory_used_bytes{")
				.contains("application=\"eureka-server\"")
				// latency histogram (percentiles in Grafana), buckets from 5 ms
				.contains("http_server_requests_seconds_bucket{");
	}
}
