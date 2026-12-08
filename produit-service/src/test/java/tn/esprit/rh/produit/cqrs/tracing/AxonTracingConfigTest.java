package tn.esprit.rh.produit.cqrs.tracing;

import brave.Tracing;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.brave.bridge.BraveCurrentTraceContext;
import io.micrometer.tracing.brave.bridge.BravePropagator;
import io.micrometer.tracing.brave.bridge.BraveTracer;
import io.micrometer.tracing.propagation.Propagator;
import org.axonframework.tracing.NoOpSpanFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Axon's SpanFactory: our Micrometer bridge when tracing is set up, Axon's no-op otherwise (Boot tests). */
class AxonTracingConfigTest {

	private static DefaultListableBeanFactory beans(Object... singletons) {
		DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
		for (int i = 0; i < singletons.length; i++) {
			factory.registerSingleton("bean" + i, singletons[i]);
		}
		return factory;
	}

	@Test
	void realTracerAndPropagatorGiveTheMicrometerBridge() {
		try (Tracing tracing = Tracing.newBuilder().build()) {
			Tracer tracer = new BraveTracer(tracing.tracer(), new BraveCurrentTraceContext(tracing.currentTraceContext()));
			DefaultListableBeanFactory factory = beans(tracer, new BravePropagator(tracing));

			assertInstanceOf(MicrometerSpanFactory.class, new AxonTracingConfig().spanFactory(
					factory.getBeanProvider(Tracer.class), factory.getBeanProvider(Propagator.class)));
		}
	}

	@Test
	void tracingOffGivesAxonsNoOpFactory() {
		DefaultListableBeanFactory noop = beans(Tracer.NOOP, Propagator.NOOP);
		DefaultListableBeanFactory none = beans();

		assertSame(NoOpSpanFactory.INSTANCE, new AxonTracingConfig().spanFactory(
				noop.getBeanProvider(Tracer.class), noop.getBeanProvider(Propagator.class)));
		assertSame(NoOpSpanFactory.INSTANCE, new AxonTracingConfig().spanFactory(
				none.getBeanProvider(Tracer.class), none.getBeanProvider(Propagator.class)));
	}
}
