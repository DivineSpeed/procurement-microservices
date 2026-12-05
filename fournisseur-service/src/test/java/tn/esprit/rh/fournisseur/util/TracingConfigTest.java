package tn.esprit.rh.fournisseur.util;

import io.micrometer.tracing.exporter.FinishedSpan;
import io.micrometer.tracing.exporter.SpanExportingPredicate;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** #52: business spans go to Zipkin, the platform's background calls do not. */
class TracingConfigTest {

	private final SpanExportingPredicate predicate = new TracingConfig().housekeepingSpansNotExported();

	private static FinishedSpan spanWith(Map<String, String> tags) {
		FinishedSpan span = mock(FinishedSpan.class);
		when(span.getTags()).thenReturn(tags);
		return span;
	}

	@Test
	void businessCallsAreExported() {
		assertThat(predicate.isExportable(spanWith(Map.of("uri", "/fournisseur/retrieve-fournisseur/{id}", "http.url", "/fournisseur/retrieve-fournisseur/{id}")))).isTrue();
		assertThat(predicate.isExportable(spanWith(Map.of()))).isTrue();
	}

	@Test
	void scrapesHealthChecksAndEurekaTrafficAreNotExported() {
		assertThat(predicate.isExportable(spanWith(Map.of("uri", "/actuator/prometheus")))).isFalse();
		assertThat(predicate.isExportable(spanWith(Map.of("http.url", "http://192.168.244.1:8091/actuator/health/liveness")))).isFalse();
		assertThat(predicate.isExportable(spanWith(Map.of("http.url", "http://localhost:8761/eureka/apps/delta")))).isFalse();
	}
}
