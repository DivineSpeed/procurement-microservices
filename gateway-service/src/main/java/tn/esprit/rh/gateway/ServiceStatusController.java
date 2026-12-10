package tn.esprit.rh.gateway;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * #71: the front's per-service status chips. For each business microservice, the instances the Gateway can route to,
 * read from its discovery client (Eureka's registry, refreshed every 5 s, only instances registered UP).
 * <p>
 * Answered by the Gateway itself: no request reaches the services, and their actuators stay unexposed (#25). A path
 * under /SpringMVC, so the same rule as the API applies (a logged-in user or admin; SecurityConfig), and no route
 * matches it. Example:
 * <pre>{"checkedAt":"...","services":[{"name":"produit-service","instances":2,"ports":[8091,8191]}, ...]}</pre>
 */
@RestController
public class ServiceStatusController {

	/** The microservices behind the Gateway's routes (config-repo/gateway-service.yml) */
	static final List<String> SERVICES = List.of("produit-service", "fournisseur-service", "operateur-service",
			"facture-service");

	private final ReactiveDiscoveryClient discovery;

	public ServiceStatusController(ReactiveDiscoveryClient discovery) {
		this.discovery = discovery;
	}

	public record ServiceStatus(String name, int instances, List<Integer> ports) {
	}

	public record Status(Instant checkedAt, List<ServiceStatus> services) {
	}

	@GetMapping("/SpringMVC/status")
	public Mono<Status> status() {
		return Flux.fromIterable(SERVICES)
				.concatMap(name -> discovery.getInstances(name)
						.map(ServiceInstance::getPort)
						.sort()
						.collectList()
						// a discovery error must not break the chip bar: that service shows 0 instances
						.timeout(Duration.ofSeconds(2), Mono.just(List.of()))
						.onErrorReturn(List.of())
						.map(ports -> new ServiceStatus(name, ports.size(), ports)))
				.collectList()
				.map(list -> new Status(Instant.now(), list));
	}
}
