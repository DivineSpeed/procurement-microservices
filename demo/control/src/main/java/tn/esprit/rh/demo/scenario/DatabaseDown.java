package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.GatewayClient.Role;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;

/** Failure type 5: MySQL stopped. A clear error quickly, the health says why, and no service needs a restart after. */
@Component
class DatabaseDown implements DemoAction {

	private static final String PRODUITS = "/SpringMVC/produit/retrieve-all-produits";

	private final Scenarios scenarios;
	private final DockerCli docker;
	private final GatewayClient gateway;
	private final Http http;
	private final String health;

	DatabaseDown(Scenarios scenarios, DockerCli docker, GatewayClient gateway, Http http, DemoProperties properties) {
		this.scenarios = scenarios;
		this.docker = docker;
		this.gateway = gateway;
		this.http = http;
		this.health = properties.produitUrls().getFirst() + "/actuator/health";
	}

	@Override
	public String id() {
		return "panne-base";
	}

	@Override
	public String title() {
		return "5. Dépendance externe : base de données inaccessible";
	}

	@Override
	public void run(RunContext context) {
		scenarios.prepare(context);
		context.phase(Step.Phase.PANNE);
		context.task("MySQL est arrêté", step -> docker.stop(Topology.MYSQL));
		context.phase(Step.Phase.REACTION);
		context.task("Un utilisateur lit les produits : Gateway → produit-service → MySQL", step -> {
			step.detail("L'erreur arrive vite : le service n'attend pas la base sans fin (3 s au lieu de 30).");
			Http.Answer answer = gateway.get(Role.USER, PRODUITS);
			step.check("HTTP 500 en moins de 5 s", "HTTP " + answer.status() + " en " + Scenarios.seconds(answer.ms()),
					answer.status() == 500 && answer.ms() < 5000);
		});
		context.task("produit-service signale lui-même le problème (Actuator health)", step -> {
			Http.Answer answer = http.get(health, Duration.ofSeconds(20));
			JsonNode database = answer.json().path("components").path("db");
			step.check("HTTP 503, base DOWN",
					"HTTP " + answer.status() + ", base " + database.path("status").asText("inconnue"),
					answer.status() == 503 && database.path("status").asText().equals("DOWN"));
			step.tech(database.path("details").path("error").asText(null));
		});
	}

	@Override
	public void restore(RunContext context) {
		context.phase(Step.Phase.RETOUR);
		context.task("MySQL redémarre", step -> {
			docker.start(Topology.MYSQL);
			scenarios.waitReady(context, step, Topology.MYSQL);
		});
		context.task("L'API répond de nouveau, sans redémarrer les services", step -> {
			context.waitFor(step, Duration.ofSeconds(90), () -> {
				int status = gateway.get(Role.USER, PRODUITS).status();
				return status == 200 ? null : "produits : HTTP " + status;
			});
			step.check("HTTP 200", "HTTP 200", true);
		});
		context.task("produit-service se déclare de nouveau en bonne santé", step -> {
			context.waitFor(step, Duration.ofSeconds(90), () -> {
				int status = http.get(health, Duration.ofSeconds(20)).status();
				return status == 200 ? null : "santé : HTTP " + status;
			});
			step.check("santé UP", "santé UP", true);
		});
	}
}
