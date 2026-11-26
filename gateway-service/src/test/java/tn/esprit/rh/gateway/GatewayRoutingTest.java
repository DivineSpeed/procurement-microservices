package tn.esprit.rh.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Starts the Gateway without Config Server and Eureka, with the same route as config-repo/gateway-service.yml.
 * With no registered instance of achat-service, the load balancer has nowhere to send the request: 503.
 * That proves the request matched the route and went to lb://achat-service.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"spring.cloud.gateway.server.webflux.routes[0].id=achat-service",
		"spring.cloud.gateway.server.webflux.routes[0].uri=lb://achat-service",
		"spring.cloud.gateway.server.webflux.routes[0].predicates[0]=Path=/SpringMVC/**",
		"management.endpoints.web.exposure.include=health,gateway",
		"management.endpoint.gateway.access=read-only"
})
@AutoConfigureWebTestClient
class GatewayRoutingTest {

	@Autowired
	private WebTestClient client;

	@Test
	void routeIsListedByTheActuator() {
		client.get().uri("/actuator/gateway/routes")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class)
				.value(body -> org.assertj.core.api.Assertions.assertThat(body)
						.contains("achat-service")
						.contains("lb://achat-service"));
	}

	@Test
	void matchingRequestGoesToTheLoadBalancer() {
		client.get().uri("/SpringMVC/produit/retrieve-all-produits")
				.exchange()
				.expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
	}

	@Test
	void unknownPathIsNotRouted() {
		client.get().uri("/unknown")
				.exchange()
				.expectStatus().isNotFound();
	}
}
