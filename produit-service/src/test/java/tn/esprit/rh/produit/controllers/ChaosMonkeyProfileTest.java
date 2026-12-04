package tn.esprit.rh.produit.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Chaos Monkey (#37) with its profile, on a real HTTP port (an injected exception must give a real 500, MockMvc would
 * rethrow it), with the REAL settings: config-repo/produit-service.yml + produit-service-chaos-monkey.yml (what the
 * Config Server serves for this profile). Only differences with production: H2, the shared readiness setting.
 * Shows the demo's sequence: armed but harmless -> exception assault on -> off -> latency assault on.
 * At most 4 business calls: under the Rate Limiter's 5 per second.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/produit-service.yml,file:../config-repo/produit-service-chaos-monkey.yml",
		"spring.datasource.url=jdbc:h2:mem:chaos;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"management.endpoint.health.probes.enabled=true"
})
@ActiveProfiles("chaos-monkey")
class ChaosMonkeyProfileTest {

	private static final String API = "/produit/retrieve-all-produits";
	private static final String ASSAULTS = "/actuator/chaosmonkey/assaults";

	@Autowired
	private TestRestTemplate http;

	private void assaults(Map<String, Object> update) {
		ResponseEntity<String> r = http.postForEntity(ASSAULTS, update, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), "assault update refused: " + r.getBody());
	}

	@Test
	void assaultsAreOffByDefaultAndSwitchedAtRuntime() {
		// armed (endpoint exposed, monkey enabled) but every assault off: the service behaves normally
		assertEquals(HttpStatus.OK, http.getForEntity("/actuator/chaosmonkey/status", String.class).getStatusCode());
		assertEquals(HttpStatus.OK, http.getForEntity(API, String.class).getStatusCode());

		// exception assault: the controller throws -> 500 (what facture-service sees as a broken dependency)
		assaults(Map.of("exceptionsActive", true));
		assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, http.getForEntity(API, String.class).getStatusCode());

		// switched off again: normal answers at once
		assaults(Map.of("exceptionsActive", false));
		assertEquals(HttpStatus.OK, http.getForEntity(API, String.class).getStatusCode());

		// latency assault (300-400 ms here to keep the test fast; 6-6.5 s in the real config)
		assaults(Map.of("latencyActive", true, "latencyRangeStart", 300, "latencyRangeEnd", 400));
		long start = System.nanoTime();
		assertEquals(HttpStatus.OK, http.getForEntity(API, String.class).getStatusCode());
		long ms = (System.nanoTime() - start) / 1_000_000;
		assertTrue(ms >= 300, "the answer should be delayed by the latency assault, took " + ms + " ms");
	}
}
