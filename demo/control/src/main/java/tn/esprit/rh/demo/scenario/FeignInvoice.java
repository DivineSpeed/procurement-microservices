package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.GatewayClient.Role;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** An invoice's Feign calls: the fournisseur checked, the prices asked to produit-service; then the whole trace. */
@Component
class FeignInvoice implements DemoAction {

	/** produit -> quantity: "Clavier mécanique" and "Souris sans fil" in the demo data */
	private static final Map<Long, Integer> LINES = new LinkedHashMap<>();

	static {
		LINES.put(3L, 2);
		LINES.put(4L, 3);
	}

	private final Scenarios scenarios;
	private final GatewayClient gateway;
	private final Traces traces;

	FeignInvoice(Scenarios scenarios, GatewayClient gateway, Traces traces) {
		this.scenarios = scenarios;
		this.gateway = gateway;
		this.traces = traces;
	}

	@Override
	public String id() {
		return "feign-facture";
	}

	@Override
	public String title() {
		return "Les appels Feign d'une facture";
	}

	@Override
	public void run(RunContext context) {
		scenarios.prepare(context);
		String traceId = Traces.newId();
		context.phase(Step.Phase.REACTION);
		context.task("Un utilisateur crée une facture de 2 lignes, sans donner les prix", step -> {
			Map<Long, JsonNode> produits = new LinkedHashMap<>();
			double expected = 0;
			for (Map.Entry<Long, Integer> line : LINES.entrySet()) {
				JsonNode produit = gateway.get(Role.USER, "/SpringMVC/produit/retrieve-produit/" + line.getKey()).json();
				produits.put(line.getKey(), produit);
				expected += produit.path("prix").asDouble() * line.getValue();
			}
			Http.Answer answer = scenarios.postInvoice(LINES, Traces.header(traceId));
			step.detail("facture-service ne connaît ni les fournisseurs ni les prix : il les demande avec OpenFeign.");
			if (answer.status() == 200) {
				step.line("fournisseur-service : le fournisseur existe", true);
			}
			for (JsonNode detail : answer.json().path("detailsFacture")) {
				JsonNode produit = produits.get(detail.path("produitId").asLong());
				if (produit != null) {
					step.line(String.format(Locale.FRANCE, "produit-service : %s, %.2f DT × %d = %.2f DT",
							produit.path("libelleProduit").asText(), produit.path("prix").asDouble(),
							detail.path("qteCommandee").asInt(), detail.path("prixTotalDetail").asDouble()), true);
				}
			}
			double total = answer.json().path("montantFacture").asDouble();
			step.check(String.format(Locale.FRANCE, "VALIDEE, %.2f DT", expected), String.format(Locale.FRANCE,
					"%s, %.2f DT", answer.json().path("statut").asText("HTTP " + answer.status()), total),
					answer.status() == 200 && Math.abs(total - expected) < 0.05);
		});
		context.task("Le trajet complet de cette requête, vu par Zipkin", step -> {
			Step.Trace trace = traces.read(context, step, traceId);
			step.trace(trace);
			step.detail("Un seul identifiant de trace, transmis d'un microservice à l'autre.");
			step.check(null, Traces.services(trace) + " microservices traversés", Traces.services(trace) == 4);
		});
	}
}
