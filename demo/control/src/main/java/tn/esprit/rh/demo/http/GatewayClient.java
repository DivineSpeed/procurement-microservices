package tn.esprit.rh.demo.http;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calls through the API Gateway with a Keycloak token (client credentials of the check scripts). A token lives 60
 * minutes; a 401 renews it once (a recreated Keycloak has new signing keys).
 */
@Component
public class GatewayClient {

	public enum Role {
		ADMIN("achat-scripts"), USER("achat-scripts-user");

		private final String clientId;

		Role(String clientId) {
			this.clientId = clientId;
		}
	}

	private record Token(String value, Instant expiresAt) {
	}

	private final Http http;
	private final DemoProperties properties;
	private final Map<Role, Token> tokens = new ConcurrentHashMap<>();

	public GatewayClient(Http http, DemoProperties properties) {
		this.http = http;
		this.properties = properties;
	}

	public Http.Answer get(Role role, String path) {
		return call(role, "GET", path, null, Map.of());
	}

	/** path: /SpringMVC/... or /actuator/... */
	public Http.Answer call(Role role, String method, String path, Object body, Map<String, String> headers) {
		Http.Answer answer = send(role, method, path, body, headers);
		if (answer.status() == 401) {
			tokens.remove(role);
			answer = send(role, method, path, body, headers);
		}
		return answer;
	}

	private Http.Answer send(Role role, String method, String path, Object body, Map<String, String> headers) {
		Map<String, String> all = new HashMap<>(headers);
		all.put("Authorization", "Bearer " + token(role));
		return http.call(method, properties.gatewayUrl() + path, body, all, Duration.ofSeconds(20));
	}

	public String token(Role role) {
		Token cached = tokens.get(role);
		if (cached != null && cached.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
			return cached.value();
		}
		String secret = role == Role.ADMIN ? properties.adminSecret() : properties.userSecret();
		String form = "grant_type=client_credentials&client_id=" + role.clientId + "&client_secret="
				+ URLEncoder.encode(secret, StandardCharsets.UTF_8);
		Http.Answer answer = http.call("POST", properties.tokenUrl(), form,
				Map.of("Content-Type", "application/x-www-form-urlencoded"), Duration.ofSeconds(10));
		String value = answer.json().path("access_token").asText("");
		if (!answer.ok() || value.isEmpty()) {
			// shown in the console: the status only, never the answer's body
			throw new IllegalStateException("Keycloak n'a pas délivré de jeton (HTTP " + answer.status() + ")");
		}
		tokens.put(role, new Token(value, Instant.now().plusSeconds(answer.json().path("expires_in").asLong(60))));
		return value;
	}
}
