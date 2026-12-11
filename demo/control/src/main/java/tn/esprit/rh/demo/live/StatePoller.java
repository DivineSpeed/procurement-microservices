package tn.esprit.rh.demo.live;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Reads the live state every 2 s, only while a console page is open. */
@Component
public class StatePoller {

	private static final Duration QUICK = Duration.ofMillis(1500);
	/** SQL, not the API: polling facture-service would fill its log and Zipkin with the console's own requests */
	private static final String PENDING = "MYSQL_PWD=\"$FACTURE_DB_PASSWORD\" mysql -u facture -N -B facture_db "
			+ "-e \"SELECT COUNT(*) FROM facture WHERE statut = 'EN_ATTENTE'\"";
	private static final Executor VIRTUAL = task -> Thread.ofVirtual().start(task);

	private final EventHub hub;
	private final DockerCli docker;
	private final EurekaRegistry eureka;
	private final Http http;
	private final DemoProperties properties;

	public StatePoller(EventHub hub, DockerCli docker, EurekaRegistry eureka, Http http, DemoProperties properties) {
		this.hub = hub;
		this.docker = docker;
		this.eureka = eureka;
		this.http = http;
		this.properties = properties;
	}

	@Scheduled(fixedDelay = 2000)
	void poll() {
		if (hub.hasPages()) {
			hub.publish("state", read());
		}
	}

	LiveState read() {
		List<DockerCli.Container> containers = containers();
		// read in parallel; a stopped container is not asked
		var services = async(containers, Topology.EUREKA, eureka::services);
		var circuit = async(containers, Topology.FACTURE, this::circuit);
		var pending = async(containers, Topology.MYSQL, this::pending);
		var chaos = orNull(() -> chaos(containers));
		return new LiveState(Instant.now(), containers, services.join(), circuit.join(), pending.join(), chaos.join());
	}

	private List<DockerCli.Container> containers() {
		try {
			List<DockerCli.Container> all = docker.containers();
			return Stream.of(Topology.PLATFORM, Topology.APPLICATION, Topology.MONITORING).flatMap(List::stream)
					.flatMap(name -> all.stream().filter(c -> c.name().equals(name))).toList();
		} catch (IllegalStateException e) {
			return List.of();
		}
	}

	private static <T> CompletableFuture<T> async(List<DockerCli.Container> containers, String container,
												  Supplier<T> read) {
		return running(containers, container) ? orNull(read) : CompletableFuture.completedFuture(null);
	}

	private static <T> CompletableFuture<T> orNull(Supplier<T> read) {
		return CompletableFuture.supplyAsync(read, VIRTUAL).exceptionally(e -> null);
	}

	private static boolean running(List<DockerCli.Container> containers, String name) {
		return containers.stream().anyMatch(c -> c.name().equals(name) && c.running());
	}

	private String circuit() {
		JsonNode state = http.get(properties.factureUrl() + "/actuator/circuitbreakers", QUICK).json()
				.path("circuitBreakers").path("produitService").path("state");
		return state.isMissingNode() ? null : state.asText();
	}

	private Integer pending() {
		DockerCli.Result result = docker.sh(Topology.MYSQL, PENDING);
		return result.ok() ? Integer.valueOf(result.out().strip()) : null;
	}

	private String chaos(List<DockerCli.Container> containers) {
		String found = null;
		for (String url : properties.produitUrls()) {
			if (!running(containers, URI.create(url).getHost())) {
				continue;
			}
			JsonNode assaults = http.get(url + "/actuator/chaosmonkey/assaults", QUICK).json();
			if (assaults.path("latencyActive").asBoolean()) {
				return "latence";
			}
			if (assaults.path("exceptionsActive").asBoolean()) {
				return "exception";
			}
			if (assaults.has("latencyActive")) {
				found = "";
			}
		}
		return found;
	}
}
