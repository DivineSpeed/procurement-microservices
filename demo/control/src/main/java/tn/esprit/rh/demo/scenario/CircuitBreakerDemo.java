package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** The circuit's whole life: closed, open after 5 failed calls, half-open after 10 s, closed after 3 good calls. */
@Component
class CircuitBreakerDemo implements DemoAction {

	private final Scenarios scenarios;
	private final Resilience resilience;
	private final ChaosMonkey chaos;
	private final String factureUrl;
	private long lastInvoice;

	CircuitBreakerDemo(Scenarios scenarios, Resilience resilience, ChaosMonkey chaos, DemoProperties properties) {
		this.scenarios = scenarios;
		this.resilience = resilience;
		this.chaos = chaos;
		this.factureUrl = properties.factureUrl();
	}

	@Override
	public String id() {
		return "resilience-circuit";
	}

	@Override
	public String title() {
		return "Circuit Breaker : couper les appels inutiles";
	}

	@Override
	public void run(RunContext context) {
		lastInvoice = 0;
		scenarios.prepare(context);
		context.phase(Step.Phase.PANNE);
		context.task("produit-service répond par une erreur HTTP 500", step -> {
			int instances = chaos.inject(ChaosMonkey.Fault.EXCEPTION);
			step.detail("panne injectée par Chaos Monkey dans " + instances + " instance(s)");
		});
		context.phase(Step.Phase.REACTION);
		context.task("Les appels échouent, le circuit s'ouvre", step -> {
			step.detail("Il s'ouvre si au moins la moitié des appels échouent, à partir de 5 appels.");
			String circuit = "fermé";
			int calls = 0;
			while (!circuit.equals("ouvert") && calls < 8) {
				calls++;
				remember(scenarios.postInvoice(Scenarios.PRODUIT));
				circuit = resilience.circuitWord(factureUrl);
				step.line("Appel " + calls + " : échec, circuit " + circuit, false);
			}
			// fewer than 5 if the re-validation job made a call meanwhile
			step.check("ouvert au 5e appel", circuit.equals("ouvert") ? "ouvert au " + calls + "e appel" : circuit,
					circuit.equals("ouvert") && calls <= 5);
		});
		context.task("Circuit ouvert : produit-service n'est même plus appelé", step -> {
			step.detail("La facture est quand même acceptée (EN_ATTENTE), sans attendre un service en panne.");
			Instant sentAt = Instant.now();
			Http.Answer answer = scenarios.postInvoice(Scenarios.PRODUIT);
			remember(answer);
			List<Resilience.Attempt> attempts = resilience.attempts(factureUrl, sentAt);
			String reason = attempts.isEmpty() ? "appel envoyé" : attempts.getLast().reason();
			step.check(Resilience.REFUSED, reason + ", HTTP " + answer.status() + " en " + Scenarios.seconds(answer.ms()),
					reason.equals(Resilience.REFUSED) && answer.status() == 202);
		});
	}

	private void remember(Http.Answer answer) {
		lastInvoice = Math.max(lastInvoice, answer.json().path("idFacture").asLong());
	}

	@Override
	public void restore(RunContext context) {
		context.phase(Step.Phase.RETOUR);
		context.task("produit-service fonctionne de nouveau", step -> chaos.set(ChaosMonkey.Fault.NONE));
		if (lastInvoice == 0) {
			return;
		}
		context.task("Après 10 s, le circuit laisse passer quelques appels d'essai", step -> {
			context.waitFor(step, Duration.ofSeconds(30),
					() -> resilience.circuitWord(factureUrl).equals("ouvert") ? "circuit ouvert" : null);
			String circuit = resilience.circuitWord(factureUrl);
			step.check("circuit semi-ouvert", "circuit " + circuit, !circuit.equals("inconnu"));
		});
		context.task("3 appels réussis : le circuit se referme", step -> {
			String circuit = resilience.circuitWord(factureUrl);
			for (int call = 1; !circuit.equals("fermé") && call <= 6; call++) {
				Http.Answer answer = scenarios.postInvoice(Scenarios.PRODUIT);
				circuit = resilience.circuitWord(factureUrl);
				step.line("Appel d'essai " + call + " : " + (answer.status() == 200 ? "réussi" : "HTTP " + answer.status())
						+ ", circuit " + circuit, answer.status() == 200);
			}
			step.check("circuit fermé", "circuit " + circuit, circuit.equals("fermé"));
		});
		scenarios.waitForJob(context, lastInvoice);
	}
}
