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
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The steps shared by the failure scenarios: prepare, create an invoice during the failure, wait for the job. */
@Component
public class Scenarios {

	private static final long FOURNISSEUR = 1;
	/** "Clavier mécanique" in the demo data */
	static final long PRODUIT = 3;
	/** The second one goes through facture-service's Feign client */
	private static final List<String> WARM_UP = List.of("produit/retrieve-produit/" + PRODUIT,
			"facture/getFactureByFournisseur/" + FOURNISSEUR);

	private final DockerCli docker;
	private final GatewayClient gateway;
	private final Resilience resilience;
	private final DemoProperties properties;

	public Scenarios(DockerCli docker, GatewayClient gateway, Resilience resilience, DemoProperties properties) {
		this.docker = docker;
		this.gateway = gateway;
		this.resilience = resilience;
		this.properties = properties;
	}

	/** Each scenario starts from a working system, with a closed circuit */
	public void prepare(RunContext context) {
		context.phase(Step.Phase.AVANT);
		context.task("Les services sont prêts, le circuit est fermé", step -> {
			List<String> needed = List.of(Topology.MYSQL, "gateway-service", Topology.PRODUIT, "fournisseur-service",
					Topology.FACTURE);
			List<DockerCli.Container> containers = docker.containers();
			List<String> missing = needed.stream()
					.filter(name -> containers.stream().noneMatch(c -> c.name().equals(name) && c.ready())).toList();
			if (!missing.isEmpty()) {
				throw new IllegalStateException("Pas prêt : " + String.join(", ", missing)
						+ ". Cliquez d'abord sur Retour à la normale.");
			}
			// warm-up: the first request after a start is slow (token, connections), which is not what the demo shows
			WARM_UP.forEach(path -> gateway.get(Role.USER, "/SpringMVC/" + path));
			resilience.reset(properties.factureUrl());
			String circuit = resilience.circuitWord(properties.factureUrl());
			if (!circuit.equals("fermé")) {
				throw new IllegalStateException("Circuit " + circuit);
			}
		});
	}

	/**
	 * The proof: a user's request during the failure is accepted (202, EN_ATTENTE), and Resilience4j's tries are shown
	 * one by one. Returns the invoice's id.
	 */
	public long createInvoice(RunContext context, long produitId, String factureUrl, int expectedTries, String why) {
		context.phase(Step.Phase.REACTION);
		return context.step("Un utilisateur crée une facture : Gateway → facture-service → produit-service", step -> {
			Instant sentAt = Instant.now();
			Http.Answer answer = postInvoice(produitId);
			String statut = answer.json().path("statut").asText("");
			long id = answer.json().path("idFacture").asLong();

			step.detail(why);
			List<Resilience.Attempt> attempts = resilience.attempts(factureUrl, sentAt);
			for (int i = 0; i < attempts.size(); i++) {
				Resilience.Attempt attempt = attempts.get(i);
				step.line("Essai " + (i + 1) + " : " + attempt.reason()
						+ (i == 0 ? "" : String.format(Locale.FRANCE, ", %.1f s plus tard", attempt.afterMs() / 1000.0)), false);
			}
			String circuit = resilience.circuitWord(factureUrl);
			step.line("Circuit Breaker : " + (circuit.equals("fermé")
					? "reste fermé (il faut au moins 5 appels pour décider)" : circuit), true);
			boolean accepted = answer.status() == 202 && statut.equals("EN_ATTENTE");
			step.line(accepted ? "Fallback : facture n° " + id + " enregistrée EN_ATTENTE" : "Fallback : pas de facture",
					accepted);
			if (!attempts.isEmpty()) {
				step.tech(attempts.getLast().error());
			}
			step.check("facture acceptée (HTTP 202), " + tries(expectedTries),
					"HTTP " + answer.status() + " en " + seconds(answer.ms()) + ", " + tries(attempts.size()),
					accepted && attempts.size() == expectedTries);
			if (id == 0) {
				throw new IllegalStateException(answer.error().isEmpty() ? "Aucune facture créée" : answer.error());
			}
			return id;
		});
	}

	Http.Answer postInvoice(long produitId) {
		return postInvoice(Map.of(produitId, 2), Map.of());
	}

	/** lines: produit -> quantity */
	Http.Answer postInvoice(Map<Long, Integer> lines, Map<String, String> headers) {
		List<Map<String, Object>> details = lines.entrySet().stream()
				.map(line -> Map.<String, Object>of("produitId", line.getKey(), "qteCommandee", line.getValue())).toList();
		return gateway.call(Role.USER, "POST", "/SpringMVC/facture/add-facture",
				Map.of("fournisseurId", FOURNISSEUR, "detailsFacture", details), headers);
	}

	/** The end of the story: the re-validation job (every 30 s) completes the invoice, without the user */
	public void waitForJob(RunContext context, long invoiceId) {
		context.task("La tâche automatique valide la facture", step -> {
			String path = "/SpringMVC/facture/retrieve-facture/" + invoiceId;
			context.waitFor(step, Duration.ofSeconds(120), () -> {
				String statut = gateway.get(Role.USER, path).json().path("statut").asText("inconnu");
				return statut.equals("VALIDEE") || statut.equals("REJETEE") ? null
						: "facture n° " + invoiceId + " : " + statut + " (la tâche passe toutes les 30 s)";
			});
			Http.Answer answer = gateway.get(Role.USER, path);
			String statut = answer.json().path("statut").asText();
			step.check("VALIDEE, sans action de l'utilisateur", String.format(Locale.FRANCE,
					"facture n° %d %s, %.2f DT", invoiceId, statut, answer.json().path("montantFacture").asDouble()),
					statut.equals("VALIDEE"));
		});
	}

	public void waitReady(RunContext context, RunContext.StepHandle step, String container) throws Exception {
		context.waitFor(step, Duration.ofSeconds(180), () -> docker.containers().stream()
				.anyMatch(c -> c.name().equals(container) && c.ready()) ? null : "démarrage de " + container);
	}

	/** Until the Gateway can route to that many instances: it learns them from Eureka, after up to ~35 s */
	public void waitInstances(RunContext context, RunContext.StepHandle step, String service, int expected)
			throws Exception {
		context.waitFor(step, Duration.ofSeconds(90), () -> {
			for (JsonNode known : gateway.get(Role.USER, "/SpringMVC/status").json().path("services")) {
				if (service.equals(known.path("name").asText()) && known.path("instances").asInt() >= expected) {
					return null;
				}
			}
			return "en attente d'Eureka";
		});
	}

	private static String tries(int count) {
		return count == 1 ? "1 seul essai" : count + " essais";
	}

	static String seconds(long ms) {
		return ms < 1000 ? ms + " ms" : String.format(Locale.FRANCE, "%.1f s", ms / 1000.0);
	}
}
