package tn.esprit.rh.fournisseur.util;

import io.micrometer.tracing.exporter.SpanExportingPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * #52: which spans are sent to Zipkin. Every request is traced (sampling 1.0), including the platform's own
 * background traffic, every few seconds: Prometheus scrapes (/actuator/prometheus), the load balancers' health
 * checks (/actuator/health/liveness), Eureka heartbeats and registry fetches (/eureka/...). Sent to Zipkin, they
 * would bury the business traces. They are still traced and still counted in the metrics: only their export is
 * skipped. Tags checked: "uri" (the URI template) and "http.url" (the full URL; the only one for some clients).
 */
@Configuration(proxyBeanMethods = false)
public class TracingConfig {

	@Bean
	public SpanExportingPredicate housekeepingSpansNotExported() {
		return span -> !isHousekeeping(span.getTags());
	}

	static boolean isHousekeeping(Map<String, String> tags) {
		return isHousekeepingPath(tags.get("uri")) || isHousekeepingPath(tags.get("http.url"));
	}

	private static boolean isHousekeepingPath(String value) {
		return value != null && (value.contains("/actuator") || value.contains("/eureka/"));
	}
}
