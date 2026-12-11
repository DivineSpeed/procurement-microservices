package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.live.EurekaRegistry;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;


/** An instance dies while the requests keep coming: no error for the user, on both paths. */
@Component
class Failover implements DemoAction {

	private static final int REQUESTS = 40;
	/** Under 5 requests per second: the only instance left has its Rate Limiter */
	private static final long PAUSE_MS = 300;
	/** Slower than that: the request waited for the dead instance, then was sent again */
	private static final long SLOW_MS = 800;

	private final Instances instances;
	private final Scenarios scenarios;
	private final DockerCli docker;
	private final EurekaRegistry eureka;

	Failover(Instances instances, Scenarios scenarios, DockerCli docker, EurekaRegistry eureka) {
		this.instances = instances;
		this.scenarios = scenarios;
		this.docker = docker;
		this.eureka = eureka;
	}

	@Override
	public String id() {
		return "charge-panne";
	}

	@Override
	public String title() {
		return "Une instance tombe en pleine activité";
	}

	@Override
	public void run(RunContext context) {
		instances.prepare(context);
		context.phase(Step.Phase.PANNE);
		context.task("La 2e instance tombe brutalement", step -> {
			docker.kill(Topology.PRODUIT_2);
			step.line(Topology.PRODUIT_2 + " ne répond plus", false);
			long known = eureka.services() == null ? 0 : eureka.services().stream()
					.filter(s -> s.name().equals(Topology.PRODUIT)).mapToLong(s -> s.instances().size()).sum();
			if (known == 2) {
				step.detail("Eureka ne le sait pas encore : il annonce toujours 2 instances.");
			}
		});
		context.phase(Step.Phase.REACTION);
		context.task("40 lectures par la Gateway, et une facture toutes les 5 lectures", step -> {
			step.detail("La Gateway réessaie sur l'autre instance, puis le contrôle de santé écarte celle qui est arrêtée.");
			long first = 0;
			long second = 0;
			int slow = 0;
			int errors = 0;
			int invoices = 0;
			int invoiceErrors = 0;
			for (int i = 1; i <= REQUESTS; i++) {
				Http.Answer answer = instances.get();
				String served = instances.served(answer);
				first += served.equals(Instances.FIRST) ? 1 : 0;
				second += served.equals(Instances.SECOND) ? 1 : 0;
				errors += answer.status() == 200 ? 0 : 1;
				slow += answer.ms() > SLOW_MS ? 1 : 0;
				step.bars(Instances.bars(first, second));
				if (i % 5 == 0) {
					int status = scenarios.postInvoice(Scenarios.PRODUIT).status();
					invoices++;
					invoiceErrors += status == 200 || status == 202 ? 0 : 1;
				}
				Thread.sleep(PAUSE_MS);
			}
			step.line((REQUESTS - errors) + " lectures réussies sur " + REQUESTS, errors == 0);
			step.line((invoices - invoiceErrors) + " factures acceptées sur " + invoices, invoiceErrors == 0);
			step.line(slow + " requête(s) ralentie(s), le temps d'essayer l'instance arrêtée", true);
			step.check("aucune erreur pour l'utilisateur",
					errors + invoiceErrors == 0 ? "aucune erreur" : (errors + invoiceErrors) + " erreur(s)",
					errors + invoiceErrors == 0);
		});
	}

	@Override
	public void restore(RunContext context) {
		context.phase(Step.Phase.RETOUR);
		if (docker.containers().stream().noneMatch(c -> c.name().equals(Topology.PRODUIT_2))) {
			return;
		}
		context.task("La 2e instance redémarre", step -> {
			docker.start(Topology.PRODUIT_2);
			scenarios.waitReady(context, step, Topology.PRODUIT_2);
		});
		context.task("Elle reçoit de nouveau sa part des requêtes", step -> {
			instances.waitForTraffic(context, step);
			long first = 0;
			long second = 0;
			for (int i = 0; i < 10; i++) {
				String served = instances.served(instances.get());
				first += served.equals(Instances.FIRST) ? 1 : 0;
				second += served.equals(Instances.SECOND) ? 1 : 0;
				step.bars(Instances.bars(first, second));
				Thread.sleep(PAUSE_MS / 2);
			}
			Instances.showShare(step, first, second);
		});
	}
}
