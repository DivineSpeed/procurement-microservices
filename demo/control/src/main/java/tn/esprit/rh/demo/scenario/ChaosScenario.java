package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.scenario.ChaosMonkey.Fault;

/** Failure types 2 (latency) and 3 (error response), injected by Chaos Monkey into produit-service. */
abstract class ChaosScenario extends InvoiceScenario {

	private final ChaosMonkey chaos;
	private final DemoProperties properties;
	private final Fault fault;
	private final String label;

	ChaosScenario(Scenarios scenarios, ChaosMonkey chaos, DemoProperties properties, Fault fault, String label) {
		super(scenarios);
		this.chaos = chaos;
		this.properties = properties;
		this.fault = fault;
		this.label = label;
	}

	@Override
	protected void breakIt(RunContext context) {
		context.task(label, step -> {
			int instances = chaos.inject(fault);
			step.detail("panne injectée par Chaos Monkey dans " + instances + " instance(s)");
		});
	}

	@Override
	protected void repair(RunContext context) {
		context.task("produit-service fonctionne de nouveau", step -> {
			chaos.set(Fault.NONE);
			step.detail("panne Chaos Monkey désactivée");
		});
	}

	@Override
	protected int expectedTries() {
		return 1;
	}

	@Override
	protected String factureUrl() {
		return properties.factureUrl();
	}

	@Component
	static class Latency extends ChaosScenario {

		Latency(Scenarios scenarios, ChaosMonkey chaos, DemoProperties properties) {
			super(scenarios, chaos, properties, Fault.LATENCY, "produit-service met plus de 6 secondes à répondre");
		}

		@Override
		public String id() {
			return "panne-latence";
		}

		@Override
		public String title() {
			return "2. Temps de réponse : latence de plus de 5 s";
		}

		@Override
		protected String whyThatManyTries() {
			return "L'appel est coupé après 3 s. Pas de nouvel essai : insister surchargerait un service déjà lent.";
		}
	}

	@Component
	static class ErrorResponse extends ChaosScenario {

		ErrorResponse(Scenarios scenarios, ChaosMonkey chaos, DemoProperties properties) {
			super(scenarios, chaos, properties, Fault.EXCEPTION, "produit-service répond par une erreur HTTP 500");
		}

		@Override
		public String id() {
			return "panne-erreur";
		}

		@Override
		public String title() {
			return "3a. Réponse en erreur : HTTP 500";
		}

		@Override
		protected String whyThatManyTries() {
			return "Pas de nouvel essai : une erreur 500 n'est pas un problème passager du réseau.";
		}
	}
}
