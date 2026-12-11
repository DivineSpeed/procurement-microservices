package tn.esprit.rh.demo.overview;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** What Prometheus monitors, and whether its last reading worked. */
@Component
public class Monitoring {

	/** port: null when the target has no port of its own (Axon Server) */
	public record Target(String name, String port, boolean up) {
	}

	/** The application's jobs: not Prometheus itself, nor Jenkins (stopped during the demo) */
	private static final Set<String> JOBS = Set.of("microservices", "spring-cloud-infra", "axonserver");

	private final Http http;
	private final String url;

	public Monitoring(Http http, DemoProperties properties) {
		this.http = http;
		this.url = properties.prometheusUrl() + "/api/v1/targets?state=active";
	}

	/** null when Prometheus does not answer */
	public List<Target> targets() {
		Http.Answer answer = http.get(url, Duration.ofSeconds(5));
		return answer.ok() ? parse(answer.json()) : null;
	}

	static List<Target> parse(JsonNode json) {
		List<Target> targets = new ArrayList<>();
		for (JsonNode target : json.path("data").path("activeTargets")) {
			JsonNode labels = target.path("labels");
			if (!JOBS.contains(labels.path("job").asText())) {
				continue;
			}
			// "14f666647229:facture-service:8094" (Eureka's instance id), or a plain name
			String[] parts = labels.path("instance").asText().split(":");
			targets.add(new Target(parts.length == 3 ? parts[1] : parts[0], parts.length == 3 ? parts[2] : null,
					target.path("health").asText().equals("up")));
		}
		targets.sort(Comparator.comparing(Target::name).thenComparing(t -> t.port() == null ? "" : t.port()));
		return targets;
	}
}
