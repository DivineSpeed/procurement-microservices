package tn.esprit.rh.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static tn.esprit.rh.gateway.JwtTestSupport.bearer;
import static tn.esprit.rh.gateway.JwtTestSupport.userToken;

/**
 * #52: the Gateway joins the caller's trace and passes it on. A request arrives with a W3C traceparent header (a
 * known trace id and the caller's span id); the produit-service instance (the JDK's HTTP server, recording the
 * headers it receives) must get ONE traceparent with the SAME trace id and a NEW span id: the Gateway's own span
 * (just forwarding the incoming header would keep the caller's span id).
 * Real routes (config-repo/gateway-service.yml), simple discovery instead of Eureka, nothing sent to Zipkin.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/gateway-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"management.endpoint.health.probes.enabled=true",
		"spring.cloud.loadbalancer.configurations=default",
		// normally from config-repo/application.yml (shared file, not imported here)
		"management.tracing.sampling.probability=1.0",
		"management.zipkin.tracing.export.enabled=false"
})
@AutoConfigureWebTestClient
// Spring Boot tests switch tracing off: bring it back (metrics too: same switch)
@AutoConfigureObservability
class GatewayTracePropagationTest {

	private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
	private static final String CALLER_SPAN_ID = "00f067aa0ba902b7";

	private static final AtomicReference<List<String>> RECEIVED_TRACEPARENT = new AtomicReference<>();
	private static final HttpServer INSTANCE = startInstance();

	@Autowired
	private WebTestClient client;

	private static HttpServer startInstance() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			server.createContext("/", exchange -> {
				RECEIVED_TRACEPARENT.set(exchange.getRequestHeaders().get("traceparent"));
				byte[] body = "[]".getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().add("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, body.length);
				try (OutputStream out = exchange.getResponseBody()) {
					out.write(body);
				}
			});
			server.start();
			return server;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@DynamicPropertySource
	static void oneProduitInstance(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.produit-service[0].uri",
				() -> "http://localhost:" + INSTANCE.getAddress().getPort());
		// #13: the Gateway checks the token's signature with JwtTestSupport's keys
		JwtTestSupport.register(registry);
	}

	@AfterAll
	static void stopInstance() {
		INSTANCE.stop(0);
	}

	@Test
	void theRoutedRequestContinuesTheCallersTraceWithTheGatewaysOwnSpan() {
		client.get().uri("/SpringMVC/produit/retrieve-all-produits")
				.header("Authorization", bearer(userToken()))
				.header("traceparent", "00-" + TRACE_ID + "-" + CALLER_SPAN_ID + "-01")
				.exchange()
				.expectStatus().isOk();

		List<String> received = RECEIVED_TRACEPARENT.get();
		assertThat(received).hasSize(1);
		assertThat(received.get(0))
				.matches("00-" + TRACE_ID + "-[0-9a-f]{16}-01")
				.doesNotContain(CALLER_SPAN_ID);
	}
}
