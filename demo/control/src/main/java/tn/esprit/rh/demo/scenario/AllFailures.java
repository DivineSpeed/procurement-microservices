package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;

import java.util.List;

/** The brief's 5 failure types, one after the other. The database last: everything depends on it. */
@Component
class AllFailures implements DemoAction {

	private final List<DemoAction> parts;

	AllFailures(ServiceCrash crash, ChaosScenario.Latency latency, ChaosScenario.ErrorResponse error,
				IncorrectResponse incorrect, WrongUrl wrongUrl, DatabaseDown database) {
		parts = List.of(crash, latency, error, incorrect, wrongUrl, database);
	}

	@Override
	public String id() {
		return "pannes-toutes";
	}

	@Override
	public String title() {
		return "Les 5 types de défaillances";
	}

	@Override
	public void run(RunContext context) {
		// its parts do the work
	}

	@Override
	public List<DemoAction> parts() {
		return parts;
	}
}
