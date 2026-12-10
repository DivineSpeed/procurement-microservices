package tn.esprit.rh.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static tn.esprit.rh.gateway.JwtTestSupport.adminToken;
import static tn.esprit.rh.gateway.JwtTestSupport.bearer;
import static tn.esprit.rh.gateway.JwtTestSupport.userToken;

/**
 * #47: the Gateway's Retry filter, with the REAL routes and filters (config-repo/gateway-service.yml).
 * produit-service has two instances (simple discovery instead of Eureka): a live one (the JDK's own HTTP server,
 * counting what it receives) and a dead one (a closed port). The round robin alternates between them.
 * The health-check mode is switched off HERE ONLY, so the dead instance stays in the rotation and the Retry filter
 * itself is tested.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/gateway-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"management.endpoint.health.probes.enabled=true",
		"spring.cloud.loadbalancer.configurations=default"
})
@AutoConfigureWebTestClient
class GatewayRetryTest {

	private static final Map<String, AtomicInteger> RECEIVED = new ConcurrentHashMap<>();
	private static final HttpServer LIVE = startLiveInstance();
	private static final int DEAD_PORT = freePort();

	@Autowired
	private WebTestClient client;

	private static HttpServer startLiveInstance() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			server.createContext("/", exchange -> {
				String key = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
				RECEIVED.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet();
				int status = key.endsWith("/500") ? 500 : 200;
				byte[] body = "[]".getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().add("Content-Type", "application/json");
				exchange.sendResponseHeaders(status, body.length);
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

	private static int freePort() {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@DynamicPropertySource
	static void twoProduitInstances(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.produit-service[0].uri",
				() -> "http://localhost:" + LIVE.getAddress().getPort());
		registry.add("spring.cloud.discovery.client.simple.instances.produit-service[1].uri",
				() -> "http://localhost:" + DEAD_PORT);		// #13: the Gateway checks the token's signature with JwtTestSupport's keys
		JwtTestSupport.register(registry);
	}

	@AfterAll
	static void stopLiveInstance() {
		LIVE.stop(0);
	}

	@BeforeEach
	void resetCounters() {
		RECEIVED.clear();
	}

	private static int received(String key) {
		AtomicInteger n = RECEIVED.get(key);
		return n == null ? 0 : n.get();
	}

	@Test
	void everyGetSucceedsEvenWhenTheRoundRobinPicksTheDeadInstance() {
		for (int i = 0; i < 6; i++) {
			client.get().uri("/SpringMVC/produit/retrieve-all-produits").header("Authorization", bearer(userToken()))
					.exchange().expectStatus().isOk();
		}
		// half of them first went to the dead instance: refused, retried on the live one; each served exactly once
		assertThat(received("GET /produit/retrieve-all-produits")).isEqualTo(6);
	}

	@Test
	void aServerErrorIsAnAnswerAndIsNotRetried() {
		client.get().uri("/SpringMVC/produit/retrieve-produit/500").header("Authorization", bearer(userToken()))
				.exchange().expectStatus().isEqualTo(500);
		// series INFORMATIONAL in the Retry filter: with the default (SERVER_ERROR) it would be resent up to 2 more times
		assertThat(received("GET /produit/retrieve-produit/500")).isEqualTo(1);
	}

	@Test
	void aPostIsNeverRetried() {
		int failed = 0;
		for (int i = 0; i < 2; i++) {   // round robin: one of two consecutive calls picks the dead instance
			HttpStatusCode status = client.post().uri("/SpringMVC/produit/add-produit")
					.header("Authorization", bearer(adminToken()))   // #13: a produit write needs the admin role
					.header("Content-Type", "application/json").bodyValue("{}")
					.exchange().returnResult(String.class).getStatus();
			if (status.is5xxServerError()) {
				failed++;
			}
		}
		// not idempotent: the one that hit the dead instance fails, it is not resent elsewhere
		assertThat(failed).isEqualTo(1);
		assertThat(received("POST /produit/add-produit")).isEqualTo(1);
	}
}
