package tn.esprit.rh.produit.cqrs.tracing;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import lombok.extern.log4j.Log4j2;
import org.axonframework.tracing.NoOpSpanFactory;
import org.axonframework.tracing.SpanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * #63: Axon's SpanFactory = our Micrometer bridge (Axon's own spanFactory bean is @ConditionalOnMissingBean, javap).
 * Every Axon component (command bus, repository, event bus, event processors, query bus, update emitter) builds its
 * spans through it. Falls back to Axon's no-op factory when tracing is not fully set up (Boot's tests switch tracing
 * off: a no-op Tracer and possibly no Propagator), so the application starts either way.
 */
@Configuration
@Log4j2
public class AxonTracingConfig {

	@Bean
	public SpanFactory spanFactory(ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
		Tracer t = tracer.getIfAvailable();
		Propagator p = propagator.getIfAvailable();
		if (t == null || t == Tracer.NOOP || p == null || p == Propagator.NOOP) {
			log.info("TRACING Axon spans off (no Micrometer tracer/propagator): NoOpSpanFactory");
			return NoOpSpanFactory.INSTANCE;
		}
		return new MicrometerSpanFactory(t, p);
	}
}
