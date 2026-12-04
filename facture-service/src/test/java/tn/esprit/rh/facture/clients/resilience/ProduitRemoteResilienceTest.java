package tn.esprit.rh.facture.clients.resilience;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;
import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import tn.esprit.rh.facture.clients.dto.ProduitDTO;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.exceptions.IncorrectResponseException;

import java.net.SocketTimeoutException;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Resilience of the produit-service calls, end to end: the real Feign client, the real Resilience4j aspects and the
 * REAL settings (config-repo/facture-service.yml is imported), against WireMock playing produit-service.
 * WireMock counts the requests it receives: that proves how many attempts were really made.
 * Only differences with production: H2 instead of MySQL, the Feign url points to WireMock (no Eureka), a 1 s
 * read timeout instead of 3 s to keep the test fast, and the one shared setting the readiness group needs.
 */
@SpringBootTest(properties = {
		"spring.config.import=file:../config-repo/facture-service.yml",
		"spring.datasource.url=jdbc:h2:mem:resilience;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"spring.cloud.openfeign.client.config.produit-service.url=http://localhost:${wiremock.server.port}",
		"spring.cloud.openfeign.client.config.default.read-timeout=1000",
		// normally from config-repo/application.yml (shared file, not imported here): the readiness group of
		// facture-service.yml includes "readinessState", which only exists when the probes are enabled
		"management.endpoint.health.probes.enabled=true",
		// no background re-validation job: only the test's own calls may reach WireMock (requests are counted)
		"facture.revalidation.enabled=false"
})
@AutoConfigureWireMock(port = 0)
class ProduitRemoteResilienceTest {

	private static final String PATH = "/produit/retrieve-produit/1";

	@Autowired
	private ProduitRemote produitRemote;
	@Autowired
	private CircuitBreakerRegistry circuitBreakers;

	private CircuitBreaker circuit;

	@BeforeEach
	void reset() {
		WireMock.reset();
		circuit = circuitBreakers.circuitBreaker(ProduitRemote.INSTANCE);
		circuit.reset();
	}

	private static void produitServiceAnswers(int status) {
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withStatus(status)));
	}

	private static void produitServiceAnswersOk() {
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withStatus(200)
				.withHeader("Content-Type", "application/json")
				.withBody("{\"idProduit\":1,\"libelleProduit\":\"Clavier\",\"prix\":45.5}")));
	}

	private static void assertRequests(int expected) {
		verify(expected, getRequestedFor(urlEqualTo(PATH)));
	}

	@Test
	void healthyServiceAnswersAtTheFirstAttempt() {
		produitServiceAnswersOk();

		ProduitDTO p = produitRemote.retrieveProduit(1L);

		assertEquals(45.5f, p.getPrix(), 0.001f);
		assertRequests(1);
	}

	@Test
	void serviceUnavailableIsRetried3TimesThenGives503() {
		produitServiceAnswers(503);

		DependencyUnavailableException e = assertThrows(DependencyUnavailableException.class,
				() -> produitRemote.retrieveProduit(1L));

		assertEquals("produit-service", e.getService());
		assertRequests(3);   // brief: up to 3 attempts, 500 ms apart
	}

	@Test
	void connectionResetIsRetried() {
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

		assertThrows(DependencyUnavailableException.class, () -> produitRemote.retrieveProduit(1L));
		assertRequests(3);
	}

	@Test
	void notFoundIsNeitherRetriedNorAFailure() {
		produitServiceAnswers(404);

		assertThrows(FeignException.NotFound.class, () -> produitRemote.retrieveProduit(1L));
		assertRequests(1);
		assertEquals(0, circuit.getMetrics().getNumberOfFailedCalls(), "a missing produit is not a failing service");
	}

	@Test
	void serverErrorIsNotRetriedButCountsAsAFailure() {
		produitServiceAnswers(500);

		assertThrows(DependencyUnavailableException.class, () -> produitRemote.retrieveProduit(1L));
		assertRequests(1);
		assertEquals(1, circuit.getMetrics().getNumberOfFailedCalls());
	}

	@Test
	void slowServiceTimesOutAndIsNotRetried() {
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withStatus(200).withFixedDelay(1500)
				.withHeader("Content-Type", "application/json").withBody("{\"idProduit\":1,\"prix\":45.5}")));

		DependencyUnavailableException e = assertThrows(DependencyUnavailableException.class,
				() -> produitRemote.retrieveProduit(1L));

		assertInstanceOf(SocketTimeoutException.class, e.getCause().getCause(), "read timeout (Feign wraps it)");
		assertRequests(1);   // retrying a slow service would only add load to it
	}

	private static void produitServiceAnswersBody(String json) {
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withStatus(200)
				.withHeader("Content-Type", "application/json").withBody(json)));
	}

	/** #37 "incorrect response": a 200 without a usable price must not price an invoice. */
	@Test
	void missingPriceIsAnIncorrectResponseCountedAsAFailureAndNotRetried() {
		produitServiceAnswersBody("{\"idProduit\":1,\"libelleProduit\":\"Clavier\"}");

		DependencyUnavailableException e = assertThrows(DependencyUnavailableException.class,
				() -> produitRemote.retrieveProduit(1L));

		assertInstanceOf(IncorrectResponseException.class, e.getCause());
		assertRequests(1);   // the same request would get the same wrong answer
		assertEquals(1, circuit.getMetrics().getNumberOfFailedCalls());
	}

	@Test
	void anotherProduitThanTheOneAskedForIsAnIncorrectResponse() {
		produitServiceAnswersBody("{\"idProduit\":2,\"libelleProduit\":\"Souris\",\"prix\":12.5}");

		DependencyUnavailableException e = assertThrows(DependencyUnavailableException.class,
				() -> produitRemote.retrieveProduit(1L));

		assertInstanceOf(IncorrectResponseException.class, e.getCause());
		assertRequests(1);
	}

	@Test
	void malformedJsonIsAFailureAndNotRetried() {
		produitServiceAnswersBody("{\"idProduit\": 1, \"prix\": ");   // truncated body

		DependencyUnavailableException e = assertThrows(DependencyUnavailableException.class,
				() -> produitRemote.retrieveProduit(1L));

		// Feign wraps a decoder RuntimeException into DecodeException (an IOException would give FeignException)
		assertInstanceOf(FeignException.class, e.getCause());
		assertFalse(e.getCause() instanceof RetryableException, "not a connection problem");
		assertRequests(1);
		assertEquals(1, circuit.getMetrics().getNumberOfFailedCalls());
	}

	@Test
	void circuitOpensAfterRepeatedFailuresThenRefusesCallsWithoutContactingTheService() {
		produitServiceAnswers(500);
		for (int i = 0; i < 5; i++) {   // minimum-number-of-calls = 5, all failed -> 100 % >= 50 %
			assertThrows(DependencyUnavailableException.class, () -> produitRemote.retrieveProduit(1L));
		}
		assertEquals(CircuitBreaker.State.OPEN, circuit.getState());

		DependencyUnavailableException e = assertThrows(DependencyUnavailableException.class,
				() -> produitRemote.retrieveProduit(1L));

		assertInstanceOf(CallNotPermittedException.class, e.getCause());
		assertRequests(5);   // the 6th call never reached produit-service
	}

	@Test
	void circuitClosesAgainWhenTheServiceRecovers() {
		circuit.transitionToOpenState();
		circuit.transitionToHalfOpenState();   // what happens by itself after wait-duration-in-open-state (10 s)
		produitServiceAnswersOk();

		for (int i = 0; i < 3; i++) {          // permitted-number-of-calls-in-half-open-state = 3
			produitRemote.retrieveProduit(1L);
		}

		assertEquals(CircuitBreaker.State.CLOSED, circuit.getState());
	}
}
