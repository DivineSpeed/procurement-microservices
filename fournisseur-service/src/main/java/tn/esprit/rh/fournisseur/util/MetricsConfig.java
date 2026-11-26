package tn.esprit.rh.fournisseur.util;

import io.github.mweirauch.micrometer.jvm.extras.ProcessMemoryMetrics;
import io.github.mweirauch.micrometer.jvm.extras.ProcessThreadMetrics;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Extra process metrics for Prometheus/Grafana (read from /proc, so only on Linux, i.e. in the container):
 * process_memory_rss_bytes / vss / swap and process_threads. Spring Boot registers MeterBinder beans automatically.
 */
@Configuration
public class MetricsConfig {

	@Bean
	public MeterBinder processMemoryMetrics() {
		return new ProcessMemoryMetrics();
	}

	@Bean
	public MeterBinder processThreadMetrics() {
		return new ProcessThreadMetrics();
	}
}
