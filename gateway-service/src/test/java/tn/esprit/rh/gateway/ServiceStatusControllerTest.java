package tn.esprit.rh.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static tn.esprit.rh.gateway.JwtTestSupport.bearer;
import static tn.esprit.rh.gateway.JwtTestSupport.userToken;

/**
 * #71: GET /SpringMVC/status with the REAL routes and security, and a simple discovery client instead of Eureka:
 * produit-service has 2 instances, fournisseur-service 1, the others none.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/gateway-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"management.endpoint.health.probes.enabled=true",
		"spring.cloud.discovery.client.simple.instances.produit-service[0].uri=http://localhost:8091",
		"spring.cloud.discovery.client.simple.instances.produit-service[1].uri=http://localhost:8191",
		"spring.cloud.discovery.client.simple.instances.fournisseur-service[0].uri=http://localhost:8092"
})
@AutoConfigureWebTestClient
class ServiceStatusControllerTest {

	@Autowired
	private WebTestClient client;

	@DynamicPropertySource
	static void keycloak(DynamicPropertyRegistry registry) {
		JwtTestSupport.register(registry);
	}

	@Test
	void listsEachServiceWithItsInstancesForALoggedInUser() {
		client.get().uri("/SpringMVC/status")
				.header(HttpHeaders.AUTHORIZATION, bearer(userToken()))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.checkedAt").isNotEmpty()
				.jsonPath("$.services.length()").isEqualTo(4)
				.jsonPath("$.services[0].name").isEqualTo("produit-service")
				.jsonPath("$.services[0].instances").isEqualTo(2)
				.jsonPath("$.services[0].ports[0]").isEqualTo(8091)
				.jsonPath("$.services[0].ports[1]").isEqualTo(8191)
				.jsonPath("$.services[1].name").isEqualTo("fournisseur-service")
				.jsonPath("$.services[1].instances").isEqualTo(1)
				.jsonPath("$.services[2].name").isEqualTo("operateur-service")
				.jsonPath("$.services[2].instances").isEqualTo(0)
				.jsonPath("$.services[3].name").isEqualTo("facture-service")
				.jsonPath("$.services[3].instances").isEqualTo(0);
	}

	@Test
	void needsAToken() {
		client.get().uri("/SpringMVC/status").exchange().expectStatus().isUnauthorized();
	}
}
