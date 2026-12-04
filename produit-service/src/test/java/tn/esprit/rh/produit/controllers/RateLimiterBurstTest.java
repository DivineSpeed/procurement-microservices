package tn.esprit.rh.produit.controllers;

import de.codecentric.spring.boot.chaos.monkey.configuration.ChaosMonkeySettings;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Rate Limiter (#36), end to end inside produit-service: the real controllers, the real @RateLimiter aspect, the real
 * 429 handler and the REAL settings (config-repo/produit-service.yml is imported: limit 5, no waiting).
 * Only differences with production: H2 instead of MySQL, the shared readiness setting, and the refresh period
 * stretched from 1 s to 60 s, so the burst can never straddle two periods (a 1 s period would make the test flaky).
 * The shipped values themselves are checked by RateLimiterConfigFileTest; the live 1 s refill by ratelimit-check.ps1.
 */
@SpringBootTest(properties = {
		"spring.config.import=file:../config-repo/produit-service.yml",
		"spring.datasource.url=jdbc:h2:mem:ratelimit;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		// normally from config-repo/application.yml (shared file, not imported here): needed by the readiness group
		"management.endpoint.health.probes.enabled=true",
		"resilience4j.ratelimiter.instances.produitApi.limit-refresh-period=60s"
})
@AutoConfigureMockMvc
class RateLimiterBurstTest {

	@Autowired
	private MockMvc mvc;

	/** One test method on purpose: the limiter's permits are shared state and are not refilled for 60 s. */
	@Test
	void burstOverTheLimitGets429WithRetryAfterForTheWholeApiOnly() throws Exception {
		// a burst of 5: all within the limit
		for (int i = 0; i < 5; i++) {
			mvc.perform(get("/produit/retrieve-all-produits")).andExpect(status().isOk());
		}
		// the 6th is refused at once: 429, Retry-After = the refresh period in seconds, RFC 7807 body
		mvc.perform(get("/produit/retrieve-all-produits"))
				.andExpect(status().isTooManyRequests())
				.andExpect(header().string("Retry-After", "60"))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(429))
				.andExpect(jsonPath("$.title").value("Too Many Requests"));
		// one limit for the whole business API: stock and categorie endpoints are refused too
		mvc.perform(get("/stock/retrieve-all-stocks")).andExpect(status().isTooManyRequests());
		mvc.perform(get("/categorieProduit/retrieve-all-categorieProduit")).andExpect(status().isTooManyRequests());
		// outside the business API (config demo, actuator): not limited
		mvc.perform(get("/config/message")).andExpect(status().isOk());
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

	/** #37: Chaos Monkey is on the classpath but inert without its "chaos-monkey" profile (this context has none). */
	@Test
	void chaosMonkeyIsInertWithoutItsProfile(@Autowired ApplicationContext context) {
		assertEquals(0, context.getBeanNamesForType(ChaosMonkeySettings.class).length);
	}
}
