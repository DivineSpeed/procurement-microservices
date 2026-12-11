package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ResilienceTest {

	@Test
	void oneLinePerTrySinceTheInvoiceWasSent() throws Exception {
		JsonNode json = new ObjectMapper().readTree("""
				{"retryEvents":[
				 {"type":"IGNORED_ERROR","creationTime":"2026-12-11T08:00:00.743586800+01:00[Africa/Tunis]","errorMessage":"ancien"},
				 {"type":"RETRY","creationTime":"2026-12-11T09:00:01.1+01:00[Africa/Tunis]","errorMessage":"Connect to http://localhost:8099 failed: Connection refused"},
				 {"type":"RETRY","creationTime":"2026-12-11T09:00:01.6+01:00[Africa/Tunis]","errorMessage":"Connect to http://localhost:8099 failed: Connection refused"},
				 {"type":"ERROR","creationTime":"2026-12-11T09:00:02.1+01:00[Africa/Tunis]","errorMessage":"Connect to http://localhost:8099 failed: Connection refused"}]}""");
		var attempts = Resilience.parse(json, Instant.parse("2026-12-11T08:00:00Z"));
		assertThat(attempts).extracting(Resilience.Attempt::reason).containsOnly("connexion refusée");
		assertThat(attempts).extracting(Resilience.Attempt::afterMs).containsExactly(0L, 500L, 500L);
	}

	@Test
	void theReasonsInPlainWords() {
		assertThat(Resilience.reason("feign.RetryableException: Read timed out executing GET http://produit-service/..."))
				.isEqualTo("pas de réponse en 3 s");
		assertThat(Resilience.reason("feign.FeignException$ServiceUnavailable: [503] during [GET] to [http://...]"))
				.isEqualTo("aucune instance disponible");
		assertThat(Resilience.reason("feign.FeignException$InternalServerError: [500 ] during [GET]"))
				.isEqualTo("erreur HTTP 500");
		assertThat(Resilience.reason("io.github.resilience4j.circuitbreaker.CallNotPermittedException: CircuitBreaker 'produitService' is OPEN"))
				.isEqualTo(Resilience.REFUSED);
		assertThat(Resilience.reason("autre chose")).isEqualTo("échec");
	}
}
