package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.http.Http;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What facture-service's Resilience4j did with its calls to produit-service, read from its actuator. */
@Component
public class Resilience {

	/** A failed try. reason: in plain words; error: the exception; afterMs: time since the try before (0 = the first) */
	public record Attempt(String reason, String error, long afterMs) {
	}

	private static final Duration TIMEOUT = Duration.ofSeconds(3);

	/** The reason of a call refused by an open circuit */
	static final String REFUSED = "circuit ouvert, appel refusé";

	/** Part of the exception's message -> plain words */
	private static final Map<String, String> REASONS = new LinkedHashMap<>();

	static {
		REASONS.put("CallNotPermittedException", REFUSED);
		REASONS.put("IncorrectResponseException", "réponse refusée, prix invalide");
		REASONS.put("Read timed out", "pas de réponse en 3 s");
		REASONS.put("timed out", "connexion impossible en 1 s");
		REASONS.put("No route to host", "machine injoignable");
		REASONS.put("Connection refused", "connexion refusée");
		REASONS.put("[503", "aucune instance disponible");
		REASONS.put("[500", "erreur HTTP 500");
		REASONS.put("[429", "trop de requêtes (HTTP 429)");
	}

	private final Http http;

	public Resilience(Http http) {
		this.http = http;
	}

	/** CLOSED, OPEN, HALF_OPEN; null when facture-service does not answer */
	public String circuit(String factureUrl) {
		JsonNode state = http.get(factureUrl + "/actuator/circuitbreakers", TIMEOUT).json()
				.path("circuitBreakers").path("produitService").path("state");
		return state.isMissingNode() ? null : state.asText();
	}

	/** The circuit's state, in French */
	public String circuitWord(String factureUrl) {
		String circuit = circuit(factureUrl);
		return circuit == null ? "inconnu" : switch (circuit) {
			case "CLOSED" -> "fermé";
			case "OPEN" -> "ouvert";
			case "HALF_OPEN" -> "semi-ouvert";
			default -> circuit;
		};
	}

	/** A closed circuit with an empty window: a run does not depend on the calls made before it */
	public void reset(String factureUrl) {
		http.call("POST", factureUrl + "/actuator/circuitbreakers/produitService", Map.of("updateState", "CLOSE"),
				Map.of(), TIMEOUT);
	}

	public List<Attempt> attempts(String factureUrl, Instant since) {
		return parse(http.get(factureUrl + "/actuator/retryevents/produitService", TIMEOUT).json(), since);
	}

	/** True if a call succeeded after one or more failed tries */
	public boolean succeededAfterRetry(String factureUrl, Instant since) {
		for (JsonNode event : http.get(factureUrl + "/actuator/retryevents/produitService", TIMEOUT).json()
				.path("retryEvents")) {
			if (event.path("type").asText().equals("SUCCESS")
					&& !ZonedDateTime.parse(event.path("creationTime").asText()).toInstant().isBefore(since)) {
				return true;
			}
		}
		return false;
	}

	/** One event per failed try: RETRY (will be tried again), then ERROR (gave up) or IGNORED_ERROR (not to be retried) */
	static List<Attempt> parse(JsonNode json, Instant since) {
		List<Attempt> attempts = new ArrayList<>();
		Instant previous = null;
		for (JsonNode event : json.path("retryEvents")) {
			Instant at = ZonedDateTime.parse(event.path("creationTime").asText()).toInstant();
			if (at.isBefore(since) || event.path("type").asText().equals("SUCCESS")) {
				continue;
			}
			String error = event.path("errorMessage").asText();
			attempts.add(new Attempt(reason(error), error, previous == null ? 0 : Duration.between(previous, at).toMillis()));
			previous = at;
		}
		return attempts;
	}

	static String reason(String error) {
		return REASONS.entrySet().stream().filter(entry -> error.contains(entry.getKey())).map(Map.Entry::getValue)
				.findFirst().orElse("échec");
	}
}
