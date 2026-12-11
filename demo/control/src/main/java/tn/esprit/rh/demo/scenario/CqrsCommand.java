package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.GatewayClient.Role;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A produit's life: each command becomes an event in Axon Server, projected into MySQL, read by a query. */
@Component
class CqrsCommand implements DemoAction {

	private final Scenarios scenarios;
	private final GatewayClient gateway;
	private final ProduitStore store;
	private long produitId;

	CqrsCommand(Scenarios scenarios, GatewayClient gateway, ProduitStore store) {
		this.scenarios = scenarios;
		this.gateway = gateway;
		this.store = store;
	}

	@Override
	public String id() {
		return "cqrs-commande";
	}

	@Override
	public String title() {
		return "Le trajet d'une commande";
	}

	@Override
	public void run(RunContext context) {
		produitId = 0;
		String code = "P-CQRS-" + LocalTime.now().format(DateTimeFormatter.ofPattern("HHmmss"));
		scenarios.prepare(context);
		context.phase(Step.Phase.DEMO);
		context.task("Commande : créer un produit à 100 DT", step -> {
			step.detail("CreateProduitCommand est traitée par l'agrégat ProduitAggregate, qui vérifie les règles.");
			Http.Answer answer = call("POST", "/produit/add-produit", body(code, 100));
			produitId = answer.json().path("idProduit").asLong();
			step.check("HTTP 200", "HTTP " + answer.status() + ", produit n° " + produitId,
					answer.status() == 200 && produitId != 0);
			if (produitId == 0) {
				throw new IllegalStateException("Produit non créé");
			}
		});
		context.task("Événement : il est enregistré dans Axon Server", step -> {
			List<String> events = showEvents(step);
			step.check("1 événement", events.size() + " événement(s)", events.size() == 1);
		});
		context.task("Projection : le produit est écrit dans MySQL", step -> {
			step.detail("ProduitProjection écoute les événements et met à jour la table produit.");
			String row = store.row(produitId);
			step.line(row.isEmpty() ? "aucune ligne" : row, !row.isEmpty());
		});
		context.task("Requête : lire le produit", step -> {
			step.detail("FindProduitByIdQuery est traitée par une méthode @QueryHandler, qui ne lit que MySQL.");
			Http.Answer answer = call("GET", "/produit/retrieve-produit/" + produitId, null);
			step.check("HTTP 200, prix 100.0", "HTTP " + answer.status() + ", prix "
					+ answer.json().path("prix").asText("absent"), answer.json().path("prix").asDouble() == 100);
		});
		context.task("Deuxième commande : changer le prix, 120 DT", step -> {
			step.detail("MySQL ne garde que l'état actuel ; Axon Server garde tout l'historique.");
			Map<String, Object> body = body(code, 120);
			body.put("idProduit", produitId);
			int status = call("PUT", "/produit/modify-produit", body).status();
			List<String> events = showEvents(step);
			String row = store.row(produitId);
			step.line("MySQL : " + row, row.endsWith("120"));
			step.check("HTTP 200, 2 événements, prix 120 dans MySQL", "HTTP " + status + ", " + events.size()
					+ " événements, prix " + row.substring(row.lastIndexOf(' ') + 1) + " dans MySQL",
					status == 200 && events.size() == 2 && row.endsWith("120"));
		});
		context.task("Commande interdite : un prix de 0 DT", step -> {
			step.detail("L'agrégat refuse la commande : aucun événement n'est créé.");
			Map<String, Object> body = body(code, 0);
			body.put("idProduit", produitId);
			int status = call("PUT", "/produit/modify-produit", body).status();
			int events = store.events(produitId).size();
			step.check("HTTP 400, toujours 2 événements", "HTTP " + status + ", " + events + " événements",
					status == 400 && events == 2);
		});
	}

	@Override
	public void restore(RunContext context) {
		if (produitId == 0) {
			return;
		}
		context.phase(Step.Phase.RETOUR);
		context.task("Le produit est supprimé : la ligne disparaît, l'historique reste", step -> {
			call("DELETE", "/produit/remove-produit/" + produitId, null);
			List<String> events = showEvents(step);
			boolean gone = store.row(produitId).isEmpty();
			step.check("0 ligne dans MySQL, 3 événements",
					(gone ? "0 ligne" : "1 ligne") + " dans MySQL, " + events.size() + " événements",
					gone && events.size() == 3);
		});
	}

	private List<String> showEvents(RunContext.StepHandle step) {
		List<String> events = store.events(produitId);
		for (int i = 0; i < events.size(); i++) {
			step.line("Événement " + (i + 1) + " : " + events.get(i), true);
		}
		return events;
	}

	private Http.Answer call(String method, String path, Object body) {
		return gateway.call(Role.ADMIN, method, "/SpringMVC" + path, body, Map.of());
	}

	private static Map<String, Object> body(String code, int prix) {
		Map<String, Object> body = new HashMap<>();
		body.put("codeProduit", code);
		body.put("libelleProduit", "Produit de démonstration CQRS");
		body.put("prix", prix);
		return body;
	}
}
