package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The same invoice with produit-service stopped: the failed Feign tries are in the trace. */
@Component
class FeignFailure implements DemoAction {

	private final Scenarios scenarios;
	private final DockerCli docker;
	private final Traces traces;
	private final List<String> stopped = new ArrayList<>();
	private long invoiceId;

	FeignFailure(Scenarios scenarios, DockerCli docker, Traces traces) {
		this.scenarios = scenarios;
		this.docker = docker;
		this.traces = traces;
	}

	@Override
	public String id() {
		return "feign-panne";
	}

	@Override
	public String title() {
		return "Les mêmes appels, produit-service arrêté";
	}

	@Override
	public void run(RunContext context) {
		stopped.clear();
		invoiceId = 0;
		scenarios.prepare(context);
		context.phase(Step.Phase.PANNE);
		context.task("produit-service est arrêté", step -> {
			for (DockerCli.Container container : docker.containers()) {
				if (List.of(Topology.PRODUIT, Topology.PRODUIT_2).contains(container.name()) && container.running()) {
					stopped.add(container.name());
					docker.kill(container.name());
					step.line(container.name() + " ne répond plus", false);
				}
			}
		});
		String traceId = Traces.newId();
		context.phase(Step.Phase.REACTION);
		context.task("Un utilisateur crée une facture", step -> {
			Http.Answer answer = scenarios.postInvoice(Map.of(Scenarios.PRODUIT, 2), Traces.header(traceId));
			invoiceId = answer.json().path("idFacture").asLong();
			String statut = answer.json().path("statut").asText("pas de facture");
			step.check("HTTP 202, EN_ATTENTE",
					"HTTP " + answer.status() + ", " + statut + ", en " + Scenarios.seconds(answer.ms()),
					answer.status() == 202 && statut.equals("EN_ATTENTE"));
		});
		context.task("Zipkin montre où la requête a échoué", step -> {
			Step.Trace trace = traces.read(context, step, traceId);
			step.trace(trace);
			step.detail("Les essais de Retry sont visibles, avec la durée de chacun.");
			long failed = trace.spans().stream().filter(span -> span.error() != null).count();
			step.check("3 essais échoués", failed + " essais échoués", failed == 3);
		});
	}

	@Override
	public void restore(RunContext context) {
		context.phase(Step.Phase.RETOUR);
		if (stopped.isEmpty()) {
			return;
		}
		context.task("produit-service redémarre", step -> {
			stopped.forEach(docker::start);
			for (String name : stopped) {
				scenarios.waitReady(context, step, name);
			}
		});
		if (invoiceId != 0) {
			scenarios.waitForJob(context, invoiceId);
		}
	}
}
