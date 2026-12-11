package tn.esprit.rh.demo.scenario;

import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

/**
 * The story of failure types 1 to 4: something breaks, an invoice is still accepted, the failure is repaired, the job
 * completes the invoice. The repair is in restore(): it always runs. (Only one action runs at a time: the fields of
 * these singletons belong to the current run.)
 */
abstract class InvoiceScenario implements DemoAction {

	protected final Scenarios scenarios;
	private long invoiceId;

	InvoiceScenario(Scenarios scenarios) {
		this.scenarios = scenarios;
	}

	protected abstract void breakIt(RunContext context) throws Exception;

	/** Must be safe to run even if breakIt() did not finish */
	protected abstract void repair(RunContext context) throws Exception;

	/** How many tries Resilience4j must make, and why (shown) */
	protected abstract int expectedTries();

	protected abstract String whyThatManyTries();

	protected long produit() {
		return Scenarios.PRODUIT;
	}

	/** The facture-service that serves the invoice */
	protected abstract String factureUrl();

	@Override
	public void run(RunContext context) throws Exception {
		invoiceId = 0;
		scenarios.prepare(context);
		context.phase(Step.Phase.PANNE);
		breakIt(context);
		invoiceId = scenarios.createInvoice(context, produit(), factureUrl(), expectedTries(), whyThatManyTries());
	}

	@Override
	public void restore(RunContext context) throws Exception {
		context.phase(Step.Phase.RETOUR);
		repair(context);
		if (invoiceId != 0) {
			scenarios.waitForJob(context, invoiceId);
		}
	}
}
