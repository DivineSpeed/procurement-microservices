package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.RunContext;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Failure type 1: every produit-service instance crashes. Nobody starts them again: Docker's restart policy does, and
 * the job completes the invoice accepted meanwhile.
 */
@Component
class ServiceCrash extends InvoiceScenario {

	private final ChaosMonkey chaos;
	private final DockerCli docker;
	private final Http http;
	private final DemoProperties properties;
	/** container -> Docker's restart count before the crash */
	private final Map<String, Integer> crashed = new LinkedHashMap<>();

	ServiceCrash(Scenarios scenarios, ChaosMonkey chaos, DockerCli docker, Http http, DemoProperties properties) {
		super(scenarios);
		this.chaos = chaos;
		this.docker = docker;
		this.http = http;
		this.properties = properties;
	}

	@Override
	public String id() {
		return "panne-arret";
	}

	@Override
	public String title() {
		return "1. Disponibilité : un service s'arrête";
	}

	@Override
	protected void breakIt(RunContext context) {
		crashed.clear();
		context.task("produit-service tombe (toutes ses instances)", step -> {
			List<DockerCli.Container> containers = docker.containers();
			List<String> urls = new ArrayList<>();
			for (String url : properties.produitUrls()) {
				String name = URI.create(url).getHost();
				if (containers.stream().anyMatch(c -> c.name().equals(name) && c.running())) {
					int restarts = docker.restarts(name);
					if (!chaos.kill(url)) {
						throw new IllegalStateException(
								"Chaos Monkey n'est pas chargé : démarrez la démonstration avec start-stack.ps1 -Demo");
					}
					crashed.put(name, restarts);
					urls.add(url);
				}
			}
			context.waitFor(step, Duration.ofSeconds(60), () -> urls.stream()
					.anyMatch(url -> http.get(url + "/actuator/health/liveness", Duration.ofSeconds(2)).ok())
					? "arrêt en cours" : null);
			crashed.keySet().forEach(name -> step.line(name + " ne répond plus", false));
		});
	}

	@Override
	protected void repair(RunContext context) {
		if (crashed.isEmpty()) {
			return;
		}
		try {
			context.task("Docker redémarre les conteneurs tout seul", step -> {
				context.waitFor(step, Duration.ofSeconds(60), () -> {
					List<String> waiting = crashed.keySet().stream()
							.filter(name -> docker.restarts(name) == crashed.get(name)).toList();
					return waiting.isEmpty() ? null : "arrêt de " + String.join(", ", waiting);
				});
				step.check("redémarrage sans intervention", "redémarrage fait par Docker", true);
			});
			context.task("produit-service est de nouveau prêt", step -> {
				for (String name : crashed.keySet()) {
					scenarios.waitReady(context, step, name);
					step.line(name + " est prêt", true);
				}
			});
			context.task("Eureka et la Gateway le connaissent de nouveau",
					step -> scenarios.waitInstances(context, step, Topology.PRODUIT, crashed.size()));
		} catch (RuntimeException e) {
			// shown as a failure, but not left stopped
			crashed.keySet().forEach(docker::start);
			throw e;
		}
	}

	@Override
	protected int expectedTries() {
		return 3;
	}

	@Override
	protected String whyThatManyTries() {
		return "Retry : jusqu'à 3 essais, espacés de 500 ms.";
	}

	@Override
	protected String factureUrl() {
		return properties.factureUrl();
	}
}
