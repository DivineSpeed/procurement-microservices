package tn.esprit.rh.facture.clients.resilience;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;
import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.exporter.FinishedSpan;
import io.micrometer.tracing.exporter.SpanReporter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.util.FeignObservationConfig;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * #52: the Feign call to produit-service stays in the caller's trace (feign-micrometer). Inside a span of facture-
 * service, the request received by produit-service (WireMock) carries a W3C traceparent with the SAME trace id and
 * a span id that is not the caller's: the Feign call's own child span. Real settings (config-repo/facture-service.yml)
 * and the real Resilience4j adapter, as in ProduitRemoteResilienceTest; nothing sent to Zipkin.
 */
@SpringBootTest(properties = {
		"spring.config.import=file:../config-repo/facture-service.yml",
		"spring.datasource.url=jdbc:h2:mem:tracing;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"spring.cloud.openfeign.client.config.produit-service.url=http://localhost:${wiremock.server.port}",
		// normally from config-repo/application.yml (shared file, not imported here)
		"management.endpoint.health.probes.enabled=true",
		"management.tracing.sampling.probability=1.0",
		"management.zipkin.tracing.export.enabled=false",
		// no background re-validation job: only the test's own call reaches WireMock
		"facture.revalidation.enabled=false"
})
@AutoConfigureWireMock(port = 0)
// Spring Boot tests switch tracing off: bring it back (metrics too: same switch)
@AutoConfigureObservability
class FeignTracePropagationTest {

	private static final String PATH = "/produit/retrieve-produit/1";

	/** Every finished span, as Zipkin would receive it (export to Zipkin itself is off). */
	private static final List<FinishedSpan> FINISHED = new CopyOnWriteArrayList<>();

	@TestConfiguration
	static class SpanCollector {
		@Bean
		SpanReporter collectFinishedSpans() {
			return FINISHED::add;
		}
	}

	@Autowired
	private ProduitRemote produitRemote;
	@Autowired
	private Tracer tracer;
	@Autowired
	private MeterRegistry meters;

	@BeforeEach
	void produitServiceAnswersOk() {
		FINISHED.clear();
		WireMock.reset();
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withStatus(200)
				.withHeader("Content-Type", "application/json")
				.withBody("{\"idProduit\":1,\"libelleProduit\":\"Clavier\",\"prix\":45.5}")));
	}

	@Test
	void theFeignCallCarriesTheCurrentTraceWithItsOwnSpan() {
		Span invoiceSpan = tracer.nextSpan().name("create-invoice").start();
		try (Tracer.SpanInScope ignored = tracer.withSpan(invoiceSpan)) {
			produitRemote.retrieveProduit(1L);
		} finally {
			invoiceSpan.end();
		}
		String traceId = invoiceSpan.context().traceId();
		String callerSpanId = invoiceSpan.context().spanId();

		verify(1, getRequestedFor(urlEqualTo(PATH))
				.withHeader("traceparent", matching("00-" + traceId + "-[0-9a-f]{16}-01")));
		// traceparent = 00-<traceId>-<parent span id>-<flags>: compare the span id SEGMENT only. Brave gives a root
		// span the lower 64 bits of its trace id as span id, so the caller's span id also appears inside the trace id.
		String received = WireMock.findAll(getRequestedFor(urlEqualTo(PATH))).get(0).getHeader("traceparent");
		String sentSpanId = received.split("-")[2];
		assertThat(sentSpanId).isNotEqualTo(callerSpanId);
	}

	/**
	 * produit-service drops the connection (an IOException in the HTTP client, retried 3 times by Resilience4j):
	 * each attempt must end as a client span marked as an error, in the caller's trace, and be counted under
	 * feign.client.requests with no "active" timer left open. feign-micrometer's own wrapper only catches
	 * FeignException: these spans were lost (FeignObservationConfig).
	 */
	@Test
	void everyFailedAttemptIsAnErrorSpanInTheTraceAndIsCounted() {
		stubFor(get(urlEqualTo(PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
		double countBefore = feignCalls();

		Span invoiceSpan = tracer.nextSpan().name("create-invoice").start();
		try (Tracer.SpanInScope ignored = tracer.withSpan(invoiceSpan)) {
			assertThrows(DependencyUnavailableException.class, () -> produitRemote.retrieveProduit(1L));
		} finally {
			invoiceSpan.end();
		}

		List<FinishedSpan> failedCalls = FINISHED.stream()
				.filter(span -> span.getKind() == Span.Kind.CLIENT)
				.filter(span -> span.getError() != null)
				.filter(span -> span.getTraceId().equals(invoiceSpan.context().traceId()))
				.toList();
		assertThat(failedCalls).hasSize(3);
		assertThat(feignCalls() - countBefore).isEqualTo(3);
		LongTaskTimer active = meters.find(FeignObservationConfig.METRIC_NAME + ".active").longTaskTimer();
		assertThat(active == null ? 0 : active.activeTasks()).isZero();
	}

	private double feignCalls() {
		return meters.find(FeignObservationConfig.METRIC_NAME).timers().stream().mapToDouble(Timer::count).sum();
	}
}