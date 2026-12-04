package tn.esprit.rh.facture.util;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.DelegatingServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.HealthCheckServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #47: Spring Cloud LoadBalancer's health-check mode in facture-service, with the REAL config file
 * (config-repo/facture-service.yml): produit-service has two instances (simple discovery instead of Eureka):
 *  - a live one: the JDK's own HTTP server answering /actuator/health/liveness with 200;
 *  - a dead one: a closed port.
 * The Feign clients' instance list must be the health-check one (it needs the RestClient bean of
 * LoadBalancerHealthCheckConfig) and must only offer the live instance.
 */
@SpringBootTest(properties = {
		"spring.config.import=file:../config-repo/facture-service.yml",
		"spring.datasource.url=jdbc:h2:mem:lbhealth;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"management.endpoint.health.probes.enabled=true",
		"facture.revalidation.enabled=false"
})
class LoadBalancerHealthCheckTest {

	private static final HttpServer LIVE = startLiveInstance();
	private static final int DEAD_PORT = freePort();

	@Autowired
	private LoadBalancerClientFactory loadBalancers;

	private static HttpServer startLiveInstance() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			server.createContext("/actuator/health/liveness", exchange -> {
				byte[] body = "{\"status\":\"UP\"}".getBytes(StandardCharsets.UTF_8);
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

	/** A port nothing listens on (opened then closed at once). */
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
				() -> "http://localhost:" + DEAD_PORT);
	}

	@AfterAll
	static void stopLiveInstance() {
		LIVE.stop(0);
	}

	@Test
	void onlyTheLiveInstanceIsOfferedToTheFeignClients() {
		ServiceInstanceListSupplier supplier = loadBalancers.getInstance("produit-service", ServiceInstanceListSupplier.class);
		assertNotNull(supplier, "no instance list for produit-service");
		assertTrue(isHealthCheckChain(supplier), "health-check mode expected, got " + supplier.getClass().getName());

		List<ServiceInstance> offered = supplier.get().blockFirst(Duration.ofSeconds(15));

		assertNotNull(offered);
		assertEquals(1, offered.size(), "the dead instance must not be offered: " + offered);
		assertEquals(LIVE.getAddress().getPort(), offered.get(0).getPort());
	}

	private static boolean isHealthCheckChain(ServiceInstanceListSupplier supplier) {
		ServiceInstanceListSupplier current = supplier;
		while (current instanceof DelegatingServiceInstanceListSupplier delegating) {
			if (delegating instanceof HealthCheckServiceInstanceListSupplier) {
				return true;
			}
			current = delegating.getDelegate();
		}
		return false;
	}
}
