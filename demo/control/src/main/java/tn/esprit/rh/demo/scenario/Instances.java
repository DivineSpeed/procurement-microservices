package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.GatewayClient.Role;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** The two produit-service instances: are they there, which one answered, how many requests each received. */
@Component
class Instances {

	/** An instance's name, as its X-Instance-Id header gives it (port), and as Docker does */
	private static final Map<String, String> NAMES = Map.of("8091", "produit-service (8091)", "8191",
			"produit-service-2 (8191)");
	static final String FIRST = NAMES.get("8091");
	static final String SECOND = NAMES.get("8191");
	private static final String PRODUITS = "/SpringMVC/produit/retrieve-all-produits";

	private final DockerCli docker;
	private final GatewayClient gateway;
	private final Http http;
	private final Scenarios scenarios;
	private final List<String> urls;

	Instances(DockerCli docker, GatewayClient gateway, Http http, Scenarios scenarios, DemoProperties properties) {
		this.docker = docker;
		this.gateway = gateway;
		this.http = http;
		this.scenarios = scenarios;
		this.urls = properties.produitUrls();
	}

	/** Both must run and be known to the Gateway, and receive its requests */
	void prepare(RunContext context) {
		scenarios.prepare(context);
		context.task("Deux instances de produit-service sont enregistrées dans Eureka", step -> {
			if (docker.containers().stream().noneMatch(c -> c.name().equals(Topology.PRODUIT_2) && c.ready())) {
				throw new IllegalStateException("La 2e instance n'est pas prête. Cliquez d'abord sur Retour à la normale.");
			}
			scenarios.waitInstances(context, step, Topology.PRODUIT, 2);
			waitForTraffic(context, step);
			step.line(FIRST, true);
			step.line(SECOND, true);
		});
	}

	/** Until the Gateway really sends requests to the 2nd instance */
	void waitForTraffic(RunContext context, RunContext.StepHandle step) throws Exception {
		context.waitFor(step, Duration.ofSeconds(90), () -> {
			for (int i = 0; i < 2; i++) {
				if (SECOND.equals(served(get()))) {
					return null;
				}
			}
			return "la Gateway n'utilise pas encore la 2e instance";
		});
	}

	/** A read through the Gateway, balanced between the instances */
	Http.Answer get() {
		return gateway.get(Role.USER, PRODUITS);
	}

	/** The instance that answered */
	String served(Http.Answer answer) {
		String id = answer.headers().getOrDefault("X-Instance-Id", "");
		return NAMES.getOrDefault(id.substring(id.lastIndexOf(':') + 1), "aucune");
	}

	/** Reads of one produit received by each instance since it started: its own counter (the calls facture-service makes) */
	long[] produitReads() {
		return urls.stream().mapToLong(url -> sumCounter(
				http.get(url + "/actuator/prometheus", Duration.ofSeconds(5)).body(),
				"uri=\"/produit/retrieve-produit/{produit-id}\"")).toArray();
	}

	static long sumCounter(String metrics, String label) {
		return metrics.lines().filter(line -> line.startsWith("http_server_requests_seconds_count{") && line.contains(label))
				.mapToLong(line -> (long) Double.parseDouble(line.substring(line.lastIndexOf(' ') + 1))).sum();
	}

	/** Ten requests in turn: about half each. Not exactly: the list of instances is refreshed every 5 s. */
	static void showShare(RunContext.StepHandle step, long first, long second) {
		step.bars(bars(first, second));
		step.check(null, first + " et " + second + " requêtes", first >= 3 && second >= 3);
	}

	static List<Step.Bar> bars(long first, long second) {
		return List.of(new Step.Bar(FIRST, first), new Step.Bar(SECOND, second));
	}
}
