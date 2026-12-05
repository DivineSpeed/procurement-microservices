package tn.esprit.rh.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #51: the Gateway's /actuator/prometheus, with the REAL shared and Gateway configuration (both config-repo files
 * imported; gateway-service.yml last, so it wins, as with the Config Server). No service instance is registered:
 * a routed request ends with 503 and must still be counted under its route.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/application.yml,file:../config-repo/gateway-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false"
})
@AutoConfigureWebTestClient
// Spring Boot tests replace the metrics export by a no-op one: bring the real Prometheus registry back
@AutoConfigureObservability(tracing = false)
class GatewayMetricsTest {

	@Autowired
	private WebTestClient client;

	@Test
	void prometheusEndpointHasPerRouteMetricsAndTheLatencyHistogram() {
		client.get().uri("/SpringMVC/produit/retrieve-all-produits")
				.exchange()
				.expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

		String body = client.get().uri("/actuator/prometheus")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class)
				.returnResult().getResponseBody();

		assertThat(body).isNotNull();
		// per-route metric (spring.cloud.gateway.server.webflux.metrics.enabled), recorded even for a failed call
		assertThat(body.lines()
				.filter(line -> line.startsWith("spring_cloud_gateway_requests_seconds_count{"))
				.filter(line -> line.contains("routeId=\"produit-service\""))
				.filter(line -> line.contains("httpStatusCode=\"503\""))
				.toList())
				.isNotEmpty();
		// shared settings from config-repo/application.yml: application tag + latency histogram
		assertThat(body)
				.contains("application=\"gateway-service\"")
				.contains("http_server_requests_seconds_bucket{");
	}
}
