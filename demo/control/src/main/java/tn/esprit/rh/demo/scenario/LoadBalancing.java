package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

/** The requests shared between two instances, on the two paths: the Gateway's (lb://) and Feign's. */
@Component
class LoadBalancing implements DemoAction {

	private static final int REQUESTS = 10;
	/** The Rate Limiter: 5 requests per second and instance */
	private static final long PAUSE_MS = 150;

	private final Instances instances;
	private final Scenarios scenarios;

	LoadBalancing(Instances instances, Scenarios scenarios) {
		this.instances = instances;
		this.scenarios = scenarios;
	}

	@Override
	public String id() {
		return "charge-repartition";
	}

	@Override
	public String title() {
		return "Répartition entre deux instances";
	}

	@Override
	public void run(RunContext context) {
		instances.prepare(context);
		context.phase(Step.Phase.REACTION);
		context.task("Chemin 1 : 10 lectures par la Gateway", step -> {
			step.detail("Route lb://produit-service : la Gateway choisit l'instance à chaque requête.");
			long first = 0;
			long second = 0;
			for (int i = 0; i < REQUESTS; i++) {
				String served = instances.served(instances.get());
				first += served.equals(Instances.FIRST) ? 1 : 0;
				second += served.equals(Instances.SECOND) ? 1 : 0;
				step.bars(Instances.bars(first, second));
				Thread.sleep(PAUSE_MS);
			}
			Instances.showShare(step, first, second);
		});
		context.task("Chemin 2 : 10 factures, facture-service appelle produit-service avec Feign", step -> {
			step.detail("Spring Cloud LoadBalancer choisit l'instance ; chaque instance compte les appels qu'elle reçoit.");
			long[] before = instances.produitReads();
			for (int i = 1; i <= REQUESTS; i++) {
				int status = scenarios.postInvoice(Scenarios.PRODUIT).status();
				if (status != 200) {
					throw new IllegalStateException("Facture " + i + " : HTTP " + status);
				}
				long[] now = instances.produitReads();
				step.bars(Instances.bars(now[0] - before[0], now[1] - before[1]));
				Thread.sleep(PAUSE_MS);
			}
			long[] after = instances.produitReads();
			Instances.showShare(step, after[0] - before[0], after[1] - before[1]);
		});
	}
}
