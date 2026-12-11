package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Instant;
import java.util.List;

/**
 * Retry that saves the call: one of the two produit-service instances is killed and the load balancer does not know
 * it yet. A first try on the dead one fails, the next one reaches the other: the invoice is valid at once.
 */
@Component
class RetryDemo implements DemoAction {

	private final Scenarios scenarios;
	private final Resilience resilience;
	private final DockerCli docker;
	private final String factureUrl;

	RetryDemo(Scenarios scenarios, Resilience resilience, DockerCli docker, DemoProperties properties) {
		this.scenarios = scenarios;
		this.resilience = resilience;
		this.docker = docker;
		this.factureUrl = properties.factureUrl();
	}

	@Override
	public String id() {
		return "resilience-retry";
	}

	@Override
	public String title() {
		return "Retry : un nouvel essai sauve l'appel";
	}

	@Override
	public void run(RunContext context) {
		scenarios.prepare(context);
		context.phase(Step.Phase.PANNE);
		context.task("Une des deux instances de produit-service tombe", step -> {
			if (docker.containers().stream().noneMatch(c -> c.name().equals(Topology.PRODUIT_2) && c.ready())) {
				throw new IllegalStateException("La 2e instance n'est pas démarrée : start-stack.ps1 -Demo");
			}
			docker.kill(Topology.PRODUIT_2);
			step.line(Topology.PRODUIT_2 + " ne répond plus (Eureka ne le sait pas encore)", false);
		});
		context.phase(Step.Phase.REACTION);
		context.task("Un utilisateur crée des factures, sans rien remarquer", step -> {
			step.detail("Les instances sont utilisées à tour de rôle : un appel tombe sur celle qui est arrêtée.");
			// round robin: one of the first calls goes to the dead instance (until the health check removes it, ~5 s)
			for (int i = 1; i <= 3; i++) {
				Instant sentAt = Instant.now();
				Http.Answer answer = scenarios.postInvoice(Scenarios.PRODUIT);
				List<Resilience.Attempt> failed = resilience.attempts(factureUrl, sentAt);
				String statut = answer.json().path("statut").asText("pas de facture");
				for (int n = 0; n < failed.size(); n++) {
					step.line("Facture " + i + ", essai " + (n + 1) + " : " + failed.get(n).reason(), false);
				}
				boolean valid = answer.status() == 200 && statut.equals("VALIDEE");
				step.line("Facture " + i + ", essai " + (failed.size() + 1) + " : " + (valid ? "réussi, " : "")
						+ "facture " + statut, valid);
				if (resilience.succeededAfterRetry(factureUrl, sentAt)) {
					step.tech(failed.isEmpty() ? null : failed.getLast().error());
					step.check("facture VALIDEE grâce à un nouvel essai",
							"facture " + statut + " en " + Scenarios.seconds(answer.ms()), valid);
					return;
				}
			}
			step.check("un nouvel essai", "aucun : l'instance arrêtée avait déjà été écartée", false);
		});
	}

	@Override
	public void restore(RunContext context) {
		context.phase(Step.Phase.RETOUR);
		context.task("La 2e instance redémarre", step -> {
			if (docker.containers().stream().anyMatch(c -> c.name().equals(Topology.PRODUIT_2))) {
				docker.start(Topology.PRODUIT_2);
				scenarios.waitReady(context, step, Topology.PRODUIT_2);
			}
		});
	}
}
