package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.GatewayClient.Role;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.RunContext;

import java.util.HashMap;
import java.util.Map;

/**
 * Failure type 3 (corrupted data): produit-service answers 200 with a produit WITHOUT a price. The aggregate refuses
 * such a price, so the read model's row is corrupted in MySQL; a normal update then rewrites it from its event. One
 * produit, P-PANNE, kept and used again by every run.
 */
@Component
class IncorrectResponse extends InvoiceScenario {

	private static final String CODE = "P-PANNE";
	private static final double PRICE = 25;

	private final GatewayClient gateway;
	private final DockerCli docker;
	private final DemoProperties properties;
	private long produitId;

	IncorrectResponse(Scenarios scenarios, GatewayClient gateway, DockerCli docker, DemoProperties properties) {
		super(scenarios);
		this.gateway = gateway;
		this.docker = docker;
		this.properties = properties;
	}

	@Override
	public String id() {
		return "panne-incorrecte";
	}

	@Override
	public String title() {
		return "3b. Réponse incorrecte : données corrompues";
	}

	@Override
	protected void breakIt(RunContext context) {
		produitId = 0;
		context.task("Un produit existe, à 25 DT", step -> {
			produitId = findOrCreate();
			step.detail("produit n° " + produitId + " (" + CODE + ")");
		});
		context.task("Son prix est effacé dans la base (données corrompues)", step -> {
			DockerCli.Result result = docker.sh(Topology.MYSQL, "MYSQL_PWD=\"$PRODUIT_DB_PASSWORD\" mysql -u produit "
					+ "produit_db -e 'UPDATE produit SET prix = 0 WHERE id_produit = " + produitId + "'");
			if (!result.ok()) {
				throw new IllegalStateException("MySQL : " + result.err().strip());
			}
		});
		context.task("produit-service renvoie ce produit, sans prix", step -> {
			Http.Answer read = gateway.get(Role.ADMIN, "/SpringMVC/produit/retrieve-produit/" + produitId);
			step.check("HTTP 200, prix 0",
					"HTTP " + read.status() + ", prix " + read.json().path("prix").asText("absent"),
					read.status() == 200 && read.json().path("prix").asDouble(-1) == 0);
		});
	}

	private long findOrCreate() {
		for (JsonNode produit : gateway.get(Role.ADMIN, "/SpringMVC/produit/retrieve-all-produits").json()) {
			if (CODE.equals(produit.path("codeProduit").asText())) {
				return produit.path("idProduit").asLong();
			}
		}
		Http.Answer created = gateway.call(Role.ADMIN, "POST", "/SpringMVC/produit/add-produit", body(), Map.of());
		long id = created.json().path("idProduit").asLong();
		if (id == 0) {
			throw new IllegalStateException("produit non créé (HTTP " + created.status() + ")");
		}
		return id;
	}

	private static Map<String, Object> body() {
		Map<String, Object> body = new HashMap<>();
		body.put("codeProduit", CODE);
		body.put("libelleProduit", "Produit de test (données corrompues)");
		body.put("prix", PRICE);
		return body;
	}

	@Override
	protected void repair(RunContext context) {
		if (produitId == 0) {
			return;
		}
		context.task("Le prix est corrigé", step -> {
			Map<String, Object> body = body();
			body.put("idProduit", produitId);
			Http.Answer answer = gateway.call(Role.ADMIN, "PUT", "/SpringMVC/produit/modify-produit", body, Map.of());
			step.check("prix 25", "HTTP " + answer.status() + ", prix " + answer.json().path("prix").asText("absent"),
					answer.status() == 200 && answer.json().path("prix").asDouble() == PRICE);
		});
	}

	@Override
	protected long produit() {
		return produitId;
	}

	@Override
	protected int expectedTries() {
		return 1;
	}

	@Override
	protected String whyThatManyTries() {
		return "La réponse est HTTP 200, mais facture-service la vérifie : un prix nul est refusé.";
	}

	@Override
	protected String factureUrl() {
		return properties.factureUrl();
	}
}
