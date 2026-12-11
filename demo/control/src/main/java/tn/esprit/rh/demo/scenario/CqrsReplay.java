package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** MySQL's produits damaged, then rebuilt from the events: the event store is the source of truth. */
@Component
class CqrsReplay implements DemoAction {

	private final Scenarios scenarios;
	private final DockerCli docker;
	private final Http http;
	private final ProduitStore store;
	private final String first;
	private final String second;
	private boolean damaged;
	private boolean rebuilt;

	CqrsReplay(Scenarios scenarios, DockerCli docker, Http http, ProduitStore store, DemoProperties properties) {
		this.scenarios = scenarios;
		this.docker = docker;
		this.http = http;
		this.store = store;
		this.first = properties.produitUrls().getFirst();
		this.second = properties.produitUrls().getLast();
	}

	@Override
	public String id() {
		return "cqrs-rejeu";
	}

	@Override
	public String title() {
		return "Reconstruire les données grâce aux événements";
	}

	@Override
	public void run(RunContext context) {
		damaged = false;
		rebuilt = false;
		scenarios.prepare(context);
		context.task("Une seule instance garde la projection (la 2e est arrêtée)", step -> {
			docker.stop(Topology.PRODUIT_2);
			context.waitFor(step, Duration.ofSeconds(60), () -> segments(first) == 2 ? null
					: "elle reprend la part de la 2e instance");
		});
		List<String> before = context.step("Les produits sont corrects", step -> {
			List<String> rows = store.rows();
			store.backup();
			step.check(null, rows.size() + " produits dans MySQL", !rows.isEmpty());
			return rows;
		});
		context.phase(Step.Phase.PANNE);
		context.task("Tous les produits sont abîmés dans MySQL", step -> {
			damaged = true;
			store.corrupt();
			step.line("nom : ???, prix : 0 DT, pour les " + before.size() + " produits", false);
		});
		context.phase(Step.Phase.REACTION);
		context.task("Les événements d'Axon Server sont rejoués", step -> {
			Http.Answer answer = http.call("POST", first + "/actuator/cqrs", Map.of("action", "replay"), Map.of(),
					Duration.ofSeconds(30));
			if (!answer.ok()) {
				throw new IllegalStateException(answer.json().path("result").asText("HTTP " + answer.status()));
			}
			context.waitFor(step, Duration.ofSeconds(90),
					() -> store.rows().equals(before) ? null : "reconstruction en cours");
			rebuilt = true;
			step.detail("La table est vidée, puis chaque événement est relu depuis le premier.");
			// positions start at 0
			step.line((position(first) + 1) + " événements relus", true);
			step.check("les " + before.size() + " produits, identiques à avant", before.size() + " produits identiques", true);
		});
	}

	@Override
	public void restore(RunContext context) {
		context.phase(Step.Phase.RETOUR);
		if (damaged) {
			if (!rebuilt) {
				context.task("Les produits sont remis depuis une copie de secours", step -> store.restoreBackup());
			}
			store.dropBackup();
		}
		if (docker.containers().stream().noneMatch(c -> c.name().equals(Topology.PRODUIT_2))) {
			return;
		}
		context.task("La 2e instance redémarre", step -> {
			docker.start(Topology.PRODUIT_2);
			scenarios.waitReady(context, step, Topology.PRODUIT_2);
		});
		context.task("Les deux instances se partagent de nouveau la projection", step -> {
			int[] tries = {0};
			context.waitFor(step, Duration.ofSeconds(90), () -> {
				if (segments(first) == 1 && segments(second) == 1) {
					return null;
				}
				// Axon Server balances them by itself; by hand if it has not after 40 s
				if (++tries[0] == 40) {
					http.call("POST", first + "/actuator/cqrs", Map.of("action", "release", "segment", 1), Map.of(),
							Duration.ofSeconds(10));
				}
				return "Axon Server répartit le travail";
			});
		});
	}

	private JsonNode projection(String url) {
		return http.get(url + "/actuator/cqrs", Duration.ofSeconds(5)).json().path("claimedHere");
	}

	/** How many of the projection's 2 segments this instance processes */
	private int segments(String url) {
		return projection(url).size();
	}

	private long position(String url) {
		long last = -1;
		for (JsonNode segment : projection(url)) {
			last = Math.max(last, segment.path("position").asLong(-1));
		}
		return last;
	}
}
