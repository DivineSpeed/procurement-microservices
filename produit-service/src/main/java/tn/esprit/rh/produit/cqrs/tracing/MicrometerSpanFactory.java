package tn.esprit.rh.produit.cqrs.tracing;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import org.axonframework.messaging.Message;
import org.axonframework.tracing.Span;
import org.axonframework.tracing.SpanAttributesProvider;
import org.axonframework.tracing.SpanFactory;
import org.axonframework.tracing.SpanScope;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * Axon Framework 4 -> Micrometer Tracing (Brave -> Zipkin), #63. Axon 4.13 only ships a no-op, a logging and an
 * OpenTelemetry SpanFactory (checked in the jars): without this bridge, the command / event / query handling of
 * produit-service is invisible in Zipkin, and the trace stops at the HTTP request.
 * - propagateContext: the current trace context (W3C "traceparent", Boot's propagation) is written into the message
 *   METADATA, so it crosses Axon Server with the command, the event (stored with it) or the query.
 * - createHandlerSpan: the handling side reads it back: the handler span is a child of the dispatching span, in the
 *   same trace, on whichever instance and thread handles the message. Axon asks for a "linked" (new) trace when the
 *   message is too old (a replayed event): a new root span then, tagged with the original traceparent.
 * - createDispatchSpan / createInternalSpan: children of the current span (the HTTP request, a handler...).
 * Span names and the axon_* attributes come from Axon (message name, payload type, aggregate id...).
 */
public class MicrometerSpanFactory implements SpanFactory {

	/** metadata key of the linked trace's context on a new root span (replayed events) */
	static final String LINKED_TRACEPARENT_TAG = "axon.linked.traceparent";

	private final Tracer tracer;
	private final Propagator propagator;
	private final List<SpanAttributesProvider> attributeProviders = new CopyOnWriteArrayList<>();

	private static final Propagator.Getter<Message<?>> METADATA_GETTER = (message, key) -> {
		Object value = message.getMetaData().get(key);
		return value == null ? null : value.toString();
	};

	public MicrometerSpanFactory(Tracer tracer, Propagator propagator) {
		this.tracer = tracer;
		this.propagator = propagator;
	}

	@Override
	public Span createRootTrace(Supplier<String> operationName) {
		return new MicrometerSpan(tracer, tracer.spanBuilder().setNoParent().name(operationName.get()));
	}

	@Override
	public Span createHandlerSpan(Supplier<String> operationName, Message<?> parentMessage, boolean isChildTrace,
								  Message<?>... linkedParents) {
		io.micrometer.tracing.Span.Builder builder;
		if (isChildTrace) {
			// parent = the context carried by the message (none -> a new trace)
			builder = propagator.extract(parentMessage, METADATA_GETTER);
		} else {
			builder = tracer.spanBuilder().setNoParent();
			Object linked = parentMessage.getMetaData().get("traceparent");
			if (linked != null) {
				builder = builder.tag(LINKED_TRACEPARENT_TAG, linked.toString());
			}
		}
		// builders are used through their return values (no assumption that they are mutable)
		builder = builder.name(operationName.get()).kind(io.micrometer.tracing.Span.Kind.CONSUMER);
		return withAttributes(new MicrometerSpan(tracer, builder), parentMessage);
	}

	@Override
	public Span createDispatchSpan(Supplier<String> operationName, Message<?> parentMessage,
								   Message<?>... linkedSiblings) {
		io.micrometer.tracing.Span.Builder builder = childOfCurrent().name(operationName.get())
				.kind(io.micrometer.tracing.Span.Kind.PRODUCER);
		return withAttributes(new MicrometerSpan(tracer, builder), parentMessage);
	}

	@Override
	public Span createInternalSpan(Supplier<String> operationName) {
		return new MicrometerSpan(tracer, childOfCurrent().name(operationName.get()));
	}

	@Override
	public Span createInternalSpan(Supplier<String> operationName, Message<?> message) {
		return withAttributes(new MicrometerSpan(tracer, childOfCurrent().name(operationName.get())), message);
	}

	@Override
	public void registerSpanAttributeProvider(SpanAttributesProvider provider) {
		attributeProviders.add(provider);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <M extends Message<?>> M propagateContext(M message) {
		io.micrometer.tracing.Span current = tracer.currentSpan();
		if (current == null) {
			return message;
		}
		Map<String, String> carrier = new HashMap<>();
		propagator.inject(current.context(), carrier, Map::put);
		return carrier.isEmpty() ? message : (M) message.andMetaData(carrier);
	}

	private io.micrometer.tracing.Span.Builder childOfCurrent() {
		io.micrometer.tracing.Span current = tracer.currentSpan();
		io.micrometer.tracing.Span.Builder builder = tracer.spanBuilder();
		return current == null ? builder.setNoParent() : builder.setParent(current.context());
	}

	private Span withAttributes(MicrometerSpan span, Message<?> message) {
		if (message != null) {
			for (SpanAttributesProvider provider : attributeProviders) {
				provider.provideForMessage(message).forEach(span::addAttribute);
			}
		}
		return span;
	}

	/** Axon's Span over a Micrometer span, created when Axon calls start() (Axon creates, then starts). */
	static final class MicrometerSpan implements Span {

		private final Tracer tracer;
		private io.micrometer.tracing.Span.Builder builder;
		private io.micrometer.tracing.Span span;

		MicrometerSpan(Tracer tracer, io.micrometer.tracing.Span.Builder builder) {
			this.tracer = tracer;
			this.builder = builder;
		}

		@Override
		public Span start() {
			if (span == null) {
				span = builder.start();
			}
			return this;
		}

		@Override
		public SpanScope makeCurrent() {
			start();
			Tracer.SpanInScope scope = tracer.withSpan(span);
			return scope::close;
		}

		@Override
		public void end() {
			if (span != null) {
				span.end();
			}
		}

		@Override
		public Span recordException(Throwable t) {
			if (span != null) {
				span.error(t);
			} else {
				builder = builder.error(t);
			}
			return this;
		}

		@Override
		public Span addAttribute(String key, String value) {
			if (span != null) {
				span.tag(key, value);
			} else {
				builder = builder.tag(key, value);
			}
			return this;
		}

		/** the Micrometer span, once started (tests) */
		io.micrometer.tracing.Span delegate() {
			return span;
		}
	}
}
