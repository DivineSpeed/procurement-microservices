package tn.esprit.rh.demo.live;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The Eureka registry, read from its REST API. */
@Component
public class EurekaRegistry {

	public record Instance(String id, String address, int port, String status) {
	}

	public record Service(String name, List<Instance> instances) {
		public boolean up() {
			return instances.stream().anyMatch(i -> "UP".equals(i.status()));
		}
	}

	private final Http http;
	private final String url;

	public EurekaRegistry(Http http, DemoProperties properties) {
		this.http = http;
		this.url = properties.eurekaUrl() + "/eureka/apps";
	}

	/** null when Eureka does not answer */
	public List<Service> services() {
		Http.Answer answer = http.get(url, Duration.ofSeconds(2));
		return answer.ok() ? parse(answer.json()) : null;
	}

	static List<Service> parse(JsonNode json) {
		List<Service> services = new ArrayList<>();
		for (JsonNode app : json.path("applications").path("application")) {
			List<Instance> instances = new ArrayList<>();
			for (JsonNode instance : app.path("instance")) {
				instances.add(new Instance(instance.path("instanceId").asText(), instance.path("ipAddr").asText(),
						instance.path("port").path("$").asInt(), instance.path("status").asText()));
			}
			instances.sort(Comparator.comparingInt(Instance::port).thenComparing(Instance::id));
			services.add(new Service(app.path("name").asText().toLowerCase(Locale.ROOT), instances));
		}
		services.sort(Comparator.comparing(Service::name));
		return services;
	}
}
