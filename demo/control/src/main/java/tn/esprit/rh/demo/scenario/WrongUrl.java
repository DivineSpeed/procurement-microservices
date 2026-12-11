package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.run.RunContext;

/**
 * Failure type 4: a bad deployment of facture-service, whose URL of produit-service is wrong (profile wrong-url), then
 * its rollback. It registers in Eureka and takes the real one's place behind the Gateway: the invoice follows the
 * normal path.
 */
@Component
class WrongUrl extends InvoiceScenario {

	private final DockerCli docker;

	WrongUrl(Scenarios scenarios, DockerCli docker) {
		super(scenarios);
		this.docker = docker;
	}

	@Override
	public String id() {
		return "panne-url";
	}

	@Override
	public String title() {
		return "4. Erreur réseau : URL mal configurée";
	}

	@Override
	protected void breakIt(RunContext context) {
		context.task("Un facture-service mal configuré est déployé", step -> {
			step.line("son adresse de produit-service : http://localhost:8099 (rien n'y répond)", false);
			docker.remove(Topology.BAD_FACTURE);
			docker.copy(Topology.FACTURE, Topology.BAD_FACTURE, Topology.NETWORK, "SPRING_PROFILES_ACTIVE", "wrong-url");
			scenarios.waitReady(context, step, Topology.BAD_FACTURE);
		});
		context.task("Il s'enregistre dans Eureka, la Gateway le découvre",
				step -> scenarios.waitInstances(context, step, Topology.FACTURE, 2));
		context.task("Le bon facture-service est arrêté", step -> docker.stop(Topology.FACTURE));
		context.task("La Gateway n'envoie plus rien au bon facture-service", step -> {
			step.detail("contrôle de santé des instances toutes les 5 s");
			Thread.sleep(12_000);
		});
	}

	@Override
	protected void repair(RunContext context) {
		try {
			context.task("Le bon facture-service redémarre", step -> {
				docker.start(Topology.FACTURE);
				scenarios.waitReady(context, step, Topology.FACTURE);
			});
			if (docker.containers().stream().anyMatch(c -> c.name().equals(Topology.BAD_FACTURE) && c.running())) {
				context.task("La Gateway le redécouvre grâce à Eureka",
						step -> scenarios.waitInstances(context, step, Topology.FACTURE, 2));
			}
		} finally {
			context.task("Le mauvais facture-service est supprimé", step -> {
				if (docker.containers().stream().anyMatch(c -> c.name().equals(Topology.BAD_FACTURE) && c.running())) {
					// graceful first: it leaves Eureka
					docker.stop(Topology.BAD_FACTURE);
				}
				docker.remove(Topology.BAD_FACTURE);
			});
		}
	}

	@Override
	protected int expectedTries() {
		return 3;
	}

	@Override
	protected String whyThatManyTries() {
		return "Retry : jusqu'à 3 essais, espacés de 500 ms.";
	}

	@Override
	protected String factureUrl() {
		return "http://" + Topology.BAD_FACTURE + ":8094";
	}
}
