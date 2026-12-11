package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;

import java.time.Duration;
import java.util.Map;

/** Chaos Monkey's faults on every running produit-service instance (they must run with the chaos-monkey profile). */
@Component
public class ChaosMonkey {

	public enum Fault {
		NONE, LATENCY, EXCEPTION
	}

	private final Http http;
	private final DemoProperties properties;

	public ChaosMonkey(Http http, DemoProperties properties) {
		this.http = http;
		this.properties = properties;
	}

	/**
	 * Crashes one instance: Chaos Monkey closes the application, then ends the JVM about 5 s later. The container's
	 * restart policy brings it back. False if Chaos Monkey did not take the order.
	 */
	public boolean kill(String url) {
		String assaults = url + "/actuator/chaosmonkey/assaults";
		return http.call("POST", assaults, Map.of("killApplicationActive", true), Map.of(), Duration.ofSeconds(5)).ok()
				&& http.call("POST", assaults + "/runtime/attack", null, Map.of(), Duration.ofSeconds(5)).ok();
	}

	/** As set(), but Chaos Monkey must be there. Returns the number of instances. */
	public int inject(Fault fault) {
		int instances = set(fault);
		if (instances == 0) {
			throw new IllegalStateException(
					"Chaos Monkey n'est pas chargé : démarrez la démonstration avec start-stack.ps1 -Demo");
		}
		return instances;
	}

	/** Returns the number of instances that took the setting */
	public int set(Fault fault) {
		int count = 0;
		for (String url : properties.produitUrls()) {
			Http.Answer answer = http.call("POST", url + "/actuator/chaosmonkey/assaults",
					Map.of("latencyActive", fault == Fault.LATENCY, "exceptionsActive", fault == Fault.EXCEPTION,
							"killApplicationActive", false),
					Map.of(), Duration.ofSeconds(5));
			if (answer.ok()) {
				count++;
			}
		}
		return count;
	}
}
