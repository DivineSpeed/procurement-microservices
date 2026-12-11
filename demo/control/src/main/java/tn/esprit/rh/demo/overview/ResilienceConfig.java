package tn.esprit.rh.demo.overview;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Resilience4j's settings, read from the Config Server: the proof that they come from Git. Only the listed keys. */
@Component
public class ResilienceConfig {

	public record Value(String pattern, String label, String value, String file) {
	}

	/** commit: the Git commit the Config Server serves; null with its local backend */
	public record Content(String commit, List<Value> values) {
	}

	private record Key(String pattern, String label, String key) {
	}

	private static final String RETRY = "resilience4j.retry.configs.default.";
	private static final String CIRCUIT = "resilience4j.circuitbreaker.configs.default.";
	private static final String LIMITER = "resilience4j.ratelimiter.configs.default.";

	private static final List<Key> FACTURE = List.of(
			new Key("Retry", "Essais au maximum", RETRY + "max-attempts"),
			new Key("Retry", "Pause entre deux essais", RETRY + "wait-duration"),
			new Key("Circuit Breaker", "Appels nécessaires pour décider", CIRCUIT + "minimum-number-of-calls"),
			new Key("Circuit Breaker", "S'ouvre à partir de (% d'échecs)", CIRCUIT + "failure-rate-threshold"),
			new Key("Circuit Breaker", "Durée d'ouverture", CIRCUIT + "wait-duration-in-open-state"),
			new Key("Circuit Breaker", "Appels d'essai pour se refermer",
					CIRCUIT + "permitted-number-of-calls-in-half-open-state"));
	private static final List<Key> PRODUIT = List.of(
			new Key("Rate Limiter", "Requêtes autorisées", LIMITER + "limit-for-period"),
			new Key("Rate Limiter", "Par période de", LIMITER + "limit-refresh-period"));

	private final Http http;
	private final String url;

	public ResilienceConfig(Http http, DemoProperties properties) {
		this.http = http;
		this.url = properties.configUrl();
	}

	public Content read() {
		JsonNode facture = http.get(url + "/facture-service/default", Duration.ofSeconds(15)).json();
		JsonNode produit = http.get(url + "/produit-service/default", Duration.ofSeconds(15)).json();
		List<Value> values = new ArrayList<>(select(facture, FACTURE));
		values.addAll(select(produit, PRODUIT));
		String commit = facture.path("version").asText("");
		return new Content(commit.length() < 7 ? null : commit.substring(0, 7), values);
	}

	private static List<Value> select(JsonNode config, List<Key> keys) {
		List<Value> values = new ArrayList<>();
		for (Key key : keys) {
			for (JsonNode source : config.path("propertySources")) {
				JsonNode value = source.path("source").path(key.key());
				if (!value.isMissingNode()) {
					String file = source.path("name").asText();
					values.add(new Value(key.pattern(), key.label(), value.asText(),
							file.substring(file.lastIndexOf('/') + 1)));
					break;
				}
			}
		}
		return values;
	}
}
