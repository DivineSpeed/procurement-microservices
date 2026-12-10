package tn.esprit.rh.gateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static tn.esprit.rh.gateway.JwtTestSupport.adminToken;
import static tn.esprit.rh.gateway.JwtTestSupport.bearer;
import static tn.esprit.rh.gateway.JwtTestSupport.userToken;

/**
 * #13: the Gateway's security with the REAL routes and the REAL token checks (config-repo/gateway-service.yml:
 * issuer, audience; signature with the keys of {@link JwtTestSupport}'s JWKS server). No service instance is
 * registered: a request that passes security reaches the load balancer and ends with 503, so 503 here means
 * "allowed", 401 "who are you?", 403 "not with this role".
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/gateway-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"management.endpoint.health.probes.enabled=true"
})
@AutoConfigureWebTestClient
class GatewaySecurityTest {

	@Autowired
	private WebTestClient client;

	@DynamicPropertySource
	static void keycloak(DynamicPropertyRegistry registry) {
		JwtTestSupport.register(registry);
	}

	private WebTestClient.ResponseSpec call(HttpMethod method, String path, String token) {
		WebTestClient.RequestBodySpec request = client.method(method).uri(path);
		if (token != null) {
			request.header(HttpHeaders.AUTHORIZATION, bearer(token));
		}
		if (method == HttpMethod.POST || method == HttpMethod.PUT) {
			request.contentType(MediaType.APPLICATION_JSON).bodyValue("{}");
		}
		return request.exchange();
	}

	@Test
	void withoutATokenTheApiAnswers401WithABearerChallengeAndAProblemBody() {
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", null)
				.expectStatus().isUnauthorized()
				.expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody()
				.jsonPath("$.status").isEqualTo(401)
				.jsonPath("$.title").isEqualTo("Unauthorized")
				.jsonPath("$.instance").isEqualTo("/SpringMVC/produit/retrieve-all-produits");
	}

	/** method, path, role of the token, expected status (503 = allowed, reached the load balancer) */
	@ParameterizedTest(name = "{2}: {0} {1} -> {3}")
	@CsvSource({
			// user: every read, creating a facture or a reglement
			"GET,    /SpringMVC/produit/retrieve-all-produits,           user,  503",
			"GET,    /SpringMVC/fournisseur/retrieve-all-fournisseurs,   user,  503",
			"GET,    /SpringMVC/facture/retrieve-all-factures,           user,  503",
			"POST,   /SpringMVC/facture/add-facture,                     user,  503",
			"POST,   /SpringMVC/reglement/add-reglement,                 user,  503",
			// user: no other write
			"POST,   /SpringMVC/produit/add-produit,                     user,  403",
			"PUT,    /SpringMVC/produit/modify-produit,                  user,  403",
			"DELETE, /SpringMVC/produit/remove-produit/1,                user,  403",
			"PUT,    /SpringMVC/facture/cancel-facture/1,                user,  403",
			"PUT,    /SpringMVC/facture/assignOperateurToFacture/1/1,    user,  403",
			"POST,   /SpringMVC/operateur/add-operateur,                 user,  403",
			// admin: everything
			"GET,    /SpringMVC/produit/retrieve-all-produits,           admin, 503",
			"POST,   /SpringMVC/produit/add-produit,                     admin, 503",
			"DELETE, /SpringMVC/produit/remove-produit/1,                admin, 503",
			"PUT,    /SpringMVC/facture/cancel-facture/1,                admin, 503",
			"POST,   /SpringMVC/facture/add-facture,                     admin, 503"
	})
	void eachRouteNeedsItsRole(String method, String path, String role, int expected) {
		String token = "admin".equals(role) ? adminToken() : userToken();
		call(HttpMethod.valueOf(method), path, token).expectStatus().isEqualTo(expected);
	}

	@Test
	void aRefusedRoleGets403WithAnInsufficientScopeChallenge() {
		call(HttpMethod.DELETE, "/SpringMVC/produit/remove-produit/1", userToken())
				.expectStatus().isForbidden()
				.expectHeader().value(HttpHeaders.WWW_AUTHENTICATE, v -> assertThat(v).startsWith("Bearer error=\"insufficient_scope\""))
				.expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.expectBody()
				.jsonPath("$.status").isEqualTo(403)
				.jsonPath("$.detail").value(d -> assertThat((String) d).contains("achat-user"));
	}

	@Test
	void aTokenWithoutRolesCannotReadEither() {
		String noRole = JwtTestSupport.token(JwtTestSupport.KEY, JwtTestSupport.ISSUER, JwtTestSupport.AUDIENCE, 300, "nobody");
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", noRole).expectStatus().isForbidden();
	}

	@Test
	void anExpiredTokenIsRefused() {
		String expired = JwtTestSupport.token(JwtTestSupport.KEY, JwtTestSupport.ISSUER, JwtTestSupport.AUDIENCE, -600,
				"achat-admin", "admin");
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", expired)
				.expectStatus().isUnauthorized()
				.expectHeader().value(HttpHeaders.WWW_AUTHENTICATE, v -> assertThat(v)
						.startsWith("Bearer error=\"invalid_token\"").contains("expired"));
	}

	@Test
	void aTokenFromAnotherIssuerIsRefused() {
		String foreign = JwtTestSupport.token(JwtTestSupport.KEY, "http://localhost:8180/realms/master",
				JwtTestSupport.AUDIENCE, 300, "achat-admin", "admin");
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", foreign)
				.expectStatus().isUnauthorized()
				.expectHeader().value(HttpHeaders.WWW_AUTHENTICATE, v -> assertThat(v).contains("iss"));
	}

	@Test
	void aTokenForAnotherAudienceIsRefused() {
		String otherAudience = JwtTestSupport.token(JwtTestSupport.KEY, JwtTestSupport.ISSUER, "another-api", 300,
				"achat-admin", "admin");
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", otherAudience)
				.expectStatus().isUnauthorized()
				.expectHeader().value(HttpHeaders.WWW_AUTHENTICATE, v -> assertThat(v).contains("aud"));
	}

	@Test
	void aTokenSignedWithAnotherKeyIsRefused() {
		String forged = JwtTestSupport.token(JwtTestSupport.FOREIGN_KEY, JwtTestSupport.ISSUER, JwtTestSupport.AUDIENCE,
				300, "achat-admin", "admin");
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", forged).expectStatus().isUnauthorized();
	}

	@Test
	void aMalformedTokenIsRefused() {
		call(HttpMethod.GET, "/SpringMVC/produit/retrieve-all-produits", "not-a-jwt").expectStatus().isUnauthorized();
	}

	@Test
	void theFrontStatusChipAndTheHealthProbesArePublic() {
		client.get().uri("/SpringMVC/actuator/health/readiness").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).value(body -> assertThat(body).contains("\"status\":\"UP\""));
		client.get().uri("/actuator/health/liveness").exchange().expectStatus().isOk();
		client.get().uri("/actuator/health").exchange().expectStatus().isOk();
		// /actuator/prometheus: public too, proven by GatewayMetricsTest (it scrapes it without a token; Boot tests
		// only have that endpoint with @AutoConfigureObservability)
	}

	@Test
	void theGatewayActuatorNeedsTheAdminRole() {
		client.get().uri("/actuator/gateway/routes").exchange().expectStatus().isUnauthorized();
		client.get().uri("/actuator/gateway/routes").header(HttpHeaders.AUTHORIZATION, bearer(userToken()))
				.exchange().expectStatus().isForbidden();
		client.get().uri("/actuator/gateway/routes").header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
				.exchange().expectStatus().isOk();
		client.post().uri("/actuator/refresh").exchange().expectStatus().isUnauthorized();
		client.post().uri("/actuator/refresh").header(HttpHeaders.AUTHORIZATION, bearer(userToken()))
				.exchange().expectStatus().isForbidden();
	}

	@Test
	void anUnknownPathNeedsATokenThenIsNotFound() {
		client.get().uri("/unknown").exchange().expectStatus().isUnauthorized();
		client.get().uri("/unknown").header(HttpHeaders.AUTHORIZATION, bearer(userToken()))
				.exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
	}
}
