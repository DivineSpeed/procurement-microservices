package tn.esprit.rh.produit.cqrs.tracing;

import brave.Tracing;
import brave.handler.MutableSpan;
import brave.handler.SpanHandler;
import brave.propagation.B3Propagation;
import brave.propagation.StrictCurrentTraceContext;
import brave.propagation.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.brave.bridge.BraveBaggageManager;
import io.micrometer.tracing.brave.bridge.BraveCurrentTraceContext;
import io.micrometer.tracing.brave.bridge.BravePropagator;
import io.micrometer.tracing.brave.bridge.BraveTracer;
import org.axonframework.commandhandling.GenericCommandMessage;
import org.axonframework.messaging.Message;
import org.axonframework.tracing.Span;
import org.axonframework.tracing.SpanScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.rh.produit.cqrs.api.DeleteProduitCommand;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Axon -> Micrometer bridge on a real Brave tracer (spans collected in memory, no Zipkin): the trace context
 * travels in the message metadata, and the handling side continues the SAME trace, as it does across Axon Server.
 */
class MicrometerSpanFactoryTest {

	private final List<MutableSpan> finished = new CopyOnWriteArrayList<>();
	private Tracing tracing;
	private Tracer tracer;
	private MicrometerSpanFactory factory;

	@BeforeEach
	void setUp() {
		tracing = Tracing.newBuilder()
				.currentTraceContext(StrictCurrentTraceContext.create())
				// one "b3" key (Brave's default writes several X-B3-* keys); the application uses W3C traceparent
				.propagationFactory(B3Propagation.newFactoryBuilder().injectFormat(B3Propagation.Format.SINGLE).build())
				.addSpanHandler(new SpanHandler() {
					@Override
					public boolean end(TraceContext context, MutableSpan span, Cause cause) {
						finished.add(span);
						return true;
					}
				})
				.build();
		tracer = new BraveTracer(tracing.tracer(), new BraveCurrentTraceContext(tracing.currentTraceContext()),
				new BraveBaggageManager());
		factory = new MicrometerSpanFactory(tracer, new BravePropagator(tracing));
		factory.registerSpanAttributeProvider(message -> Map.of("axon_payload_type", message.getPayloadType().getSimpleName()));
	}

	@AfterEach
	void tearDown() {
		tracing.close();
	}

	private MutableSpan finishedSpan(String name) {
		return finished.stream().filter(s -> name.equals(s.name())).findFirst()
				.orElseThrow(() -> new AssertionError(name + " not finished; finished: " + finished));
	}

	@Test
	void theHandlerContinuesTheDispatchersTraceThroughTheMessageMetadata() throws Exception {
		Message<?> command = GenericCommandMessage.asCommandMessage(new DeleteProduitCommand(7L));
		io.micrometer.tracing.Span request = tracer.nextSpan().name("http post").start();
		Message<?> sent;
		try (Tracer.SpanInScope ignored = tracer.withSpan(request)) {
			Span dispatch = factory.createDispatchSpan(() -> "dispatch", command).start();
			try (SpanScope scope = dispatch.makeCurrent()) {
				sent = factory.propagateContext(command);
			}
			dispatch.end();
		}
		request.end();
		assertNotNull(sent.getMetaData().get("b3"), "trace context written into the metadata: " + sent.getMetaData());

		// handling side: another thread, nothing current, only the message (as after Axon Server)
		Thread handler = new Thread(() -> {
			Span handling = factory.createHandlerSpan(() -> "handle", sent, true).start();
			try (SpanScope scope = handling.makeCurrent()) {
				factory.createInternalSpan(() -> "projection", sent).start().end();
			}
			handling.end();
		});
		handler.start();
		handler.join();

		MutableSpan dispatched = finishedSpan("dispatch");
		MutableSpan handled = finishedSpan("handle");
		MutableSpan internal = finishedSpan("projection");
		assertEquals(request.context().traceId(), dispatched.traceId());
		assertEquals(request.context().spanId(), dispatched.parentId());
		assertEquals(dispatched.traceId(), handled.traceId(), "one trace from the request to the handler");
		assertEquals(dispatched.id(), handled.parentId());
		assertEquals(handled.id(), internal.parentId(), "spans inside the handler are its children");
		assertEquals(brave.Span.Kind.PRODUCER, dispatched.kind());
		assertEquals(brave.Span.Kind.CONSUMER, handled.kind());
		assertEquals("DeleteProduitCommand", handled.tags().get("axon_payload_type"), "Axon's attributes as tags");
	}

	@Test
	void aLinkedHandlerStartsANewTraceTaggedWithTheOriginalContext() {
		Message<?> old = GenericCommandMessage.asCommandMessage(new DeleteProduitCommand(7L))
				.andMetaData(Map.of("traceparent", "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01"));

		factory.createHandlerSpan(() -> "replayed", old, false).start().end();

		MutableSpan replayed = finishedSpan("replayed");
		assertNull(replayed.parentId(), "a root span: replayed events do not join old traces");
		assertNotEquals("0af7651916cd43dd8448eb211c80319c", replayed.traceId());
		assertEquals("00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01",
				replayed.tags().get(MicrometerSpanFactory.LINKED_TRACEPARENT_TAG));
	}

	@Test
	void anExceptionIsRecordedOnTheSpan() {
		Span failing = factory.createInternalSpan(() -> "failing").start();
		failing.recordException(new IllegalStateException("boom"));
		failing.end();

		assertEquals("boom", finishedSpan("failing").error().getMessage());
	}

	@Test
	void withoutCurrentSpanNothingIsAddedToTheMessage() {
		Message<?> command = GenericCommandMessage.asCommandMessage(new DeleteProduitCommand(7L));

		assertSame(command, factory.propagateContext(command));
	}

	@Test
	void aRootTraceHasNoParent() {
		factory.createRootTrace(() -> "root").start().end();

		assertNull(finishedSpan("root").parentId());
	}
}
