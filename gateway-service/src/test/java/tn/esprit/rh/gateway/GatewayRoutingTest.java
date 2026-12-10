package tn.esprit.rh.gateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static tn.esprit.rh.gateway.JwtTestSupport.adminToken;
import static tn.esprit.rh.gateway.JwtTestSupport.bearer;
import static tn.esprit.rh.gateway.JwtTestSupport.userToken;

/**
 * Starts the Gateway without Config Server and Eureka, with the REAL routes: config-repo/gateway-service.yml is
 * imported as a file. No service instance is registered, so a request that matches a lb:// route ends with 503
 * (the load balancer has nowhere to send it); a request that matches no route gets 404.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/gateway-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		// normally from config-repo/application.yml (shared file, not imported here)
		"management.endpoint.health.probes.enabled=true"
})
@AutoConfigureWebTestClient
class GatewayRoutingTest {

	@Autowired
	private WebTestClient client;

	@DynamicPropertySource
	static void keycloak(DynamicPropertyRegistry registry) {
		// #13: the Gateway checks the token's signature with JwtTestSupport's keys (security itself: GatewaySecurityTest)
		JwtTestSupport.register(registry);
	}

	@Test
	void oneRoutePerServiceAndNoMoreMonolith() {
		client.get().uri("/actuator/gateway/routes")
				.header("Authorization", bearer(adminToken()))   // #13: admin only
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class)
				.value(body -> assertThat(body)
						.contains("lb://produit-service", "lb://fournisseur-service",
								"lb://operateur-service", "lb://facture-service")
						.contains("RewritePath")
						.doesNotContain("achat-service"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"/SpringMVC/produit/retrieve-all-produits",
			"/SpringMVC/stock/retrieve-all-stocks",
			"/SpringMVC/categorieProduit/retrieve-all-categorieProduit",
			"/SpringMVC/config/message",
			"/SpringMVC/fournisseur/retrieve-all-fournisseurs",
			"/SpringMVC/secteurActivite/retrieve-all-secteurActivite",
			"/SpringMVC/operateur/retrieve-all-operateurs",
			"/SpringMVC/facture/retrieve-all-factures",
			"/SpringMVC/reglement/retrieve-all-reglements"
	})
	void everyFrontPathGoesToTheLoadBalancer(String path) {
		client.get().uri(path)
				.header("Authorization", bearer(userToken()))
				.exchange()
				.expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
	}

	@Test
	void frontReadinessIsAnsweredByTheGatewayItself() {
		// forward:/actuator/health/readiness: handled by the Gateway's own actuator, no service involved
		// #13: public, no token (the front's status chip polls it before any login)
		client.get().uri("/SpringMVC/actuator/health/readiness")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class)
				.value(body -> assertThat(body).contains("\"status\":\"UP\""));
	}

	@Test
	void servicesActuatorsAreNotRouted() {
		client.get().uri("/SpringMVC/actuator/env")
				.header("Authorization", bearer(userToken()))
				.exchange()
				.expectStatus().isNotFound();
	}

	@Test
	void unknownPathIsNotRouted() {
		client.get().uri("/unknown")
				.header("Authorization", bearer(userToken()))   // without a token: 401 (GatewaySecurityTest)
				.exchange()
				.expectStatus().isNotFound();
	}
}
