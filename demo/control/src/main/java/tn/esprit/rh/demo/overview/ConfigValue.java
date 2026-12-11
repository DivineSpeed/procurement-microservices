package tn.esprit.rh.demo.overview;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** The demo value "produit.message": in the Config Server (from Git), and in each running produit-service instance. */
@Component
public class ConfigValue {

	/** value: null when the instance does not answer */
	public record Instance(String name, String value) {
	}

	/** commit: the Git commit the Config Server serves; null with its local backend */
	public record Content(String value, String commit, List<Instance> instances) {
	}

	/** "Not sampled": the console's polling must not fill Zipkin */
	private static final Map<String, String> NOT_TRACED = Map.of("traceparent",
			"00-00000000000000000000000000000001-0000000000000001-00");

	private final Http http;
	private final DemoProperties properties;

	public ConfigValue(Http http, DemoProperties properties) {
		this.http = http;
		this.properties = properties;
	}

	public Content read() {
		JsonNode config = http.get(properties.configUrl() + "/produit-service/default", Duration.ofSeconds(15)).json();
		String value = null;
		for (JsonNode source : config.path("propertySources")) {
			JsonNode message = source.path("source").path("produit.message");
			if (!message.isMissingNode()) {
				value = message.asText();
				break;
			}
		}
		String commit = config.path("version").asText("");
		return new Content(value, commit.length() < 7 ? null : commit.substring(0, 7),
				properties.produitUrls().stream().map(url -> new Instance(name(url), inService(url))).toList());
	}

	private String inService(String url) {
		JsonNode message = http.call("GET", url + "/config/message", null, NOT_TRACED, Duration.ofSeconds(3)).json()
				.path("message");
		return message.isMissingNode() ? null : message.asText();
	}

	/** produit-service, produit-service-2: the container's name */
	public static String name(String url) {
		return URI.create(url).getHost();
	}
}
