package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.GatewayClient.Role;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * The same requests without a token, as a user, as an administrator, and with a forged token: the Gateway decides. No
 * data is changed: the only write that is allowed deletes a produit that does not exist.
 */
@Component
class SecurityDemo implements DemoAction {

	private static final String READ = "/SpringMVC/produit/retrieve-all-produits";
	private static final String DELETE = "/SpringMVC/produit/remove-produit/999999";
	private static final String ADMIN_ROUTE = "/actuator/gateway/routes";

	private final GatewayClient gateway;
	private final Http http;
	private final ObjectMapper mapper;
	private final String gatewayUrl;

	SecurityDemo(GatewayClient gateway, Http http, ObjectMapper mapper, DemoProperties properties) {
		this.gateway = gateway;
		this.http = http;
		this.mapper = mapper;
		this.gatewayUrl = properties.gatewayUrl();
	}

	@Override
	public String id() {
		return "securite-acces";
	}

	@Override
	public String title() {
		return "Qui a le droit de faire quoi ?";
	}

	@Override
	public void run(RunContext context) {
		context.phase(Step.Phase.AVANT);
		context.task("Keycloak délivre un jeton (JWT) à chaque identité", step -> {
			step.detail("Le jeton est signé par Keycloak. La Gateway vérifie la signature, l'émetteur, l'expiration et le rôle.");
			showToken(step, "utilisateur", Role.USER, "user");
			showToken(step, "administrateur", Role.ADMIN, "admin");
		});
		context.phase(Step.Phase.DEMO);
		context.task("Lire les produits : il faut être connecté", step -> compare(step, "GET", READ,
				401, 200, 200, "la liste des produits"));
		context.task("Supprimer un produit : réservé à l'administrateur", step -> {
			step.detail("Le produit n° 999999 n'existe pas : l'administrateur est autorisé, mais rien n'est supprimé.");
			compare(step, "DELETE", DELETE, 401, 403, 404, "produit introuvable");
		});
		context.task("Voir la configuration de la Gateway : réservé à l'administrateur",
				step -> compare(step, "GET", ADMIN_ROUTE, 401, 403, 200, "la liste des routes"));
		context.task("Un faux jeton : celui de l'administrateur, modifié", step -> {
			step.detail("Un seul caractère de la signature est changé.");
			int status = http.call("GET", gatewayUrl + READ, null,
					Map.of("Authorization", "Bearer " + forge(gateway.token(Role.ADMIN))), Duration.ofSeconds(15)).status();
			step.check("HTTP 401", "HTTP " + status, status == 401);
		});
	}

	/** What the token says; the token itself is never shown */
	private void showToken(RunContext.StepHandle step, String who, Role role, String expectedRole) throws IOException {
		JsonNode claims = mapper.readTree(Base64.getUrlDecoder().decode(gateway.token(role).split("\\.")[1]));
		List<String> roles = new ArrayList<>();
		claims.path("realm_access").path("roles").forEach(node -> roles.add(node.asText()));
		long minutes = (claims.path("exp").asLong() - claims.path("iat").asLong()) / 60;
		step.line("Jeton " + who + " : rôle " + String.join(", ", roles) + ", valable " + minutes + " min, émis par "
				+ claims.path("iss").asText(), roles.contains(expectedRole));
	}

	/** The same request with the three identities */
	private void compare(RunContext.StepHandle step, String method, String path, int anonymous, int user, int admin,
						 String adminResult) {
		int[] got = {http.call(method, gatewayUrl + path, null, Map.of(), Duration.ofSeconds(15)).status(),
				gateway.call(Role.USER, method, path, null, Map.of()).status(),
				gateway.call(Role.ADMIN, method, path, null, Map.of()).status()};
		step.line("Sans jeton : " + meaning(got[0], ""), got[0] == anonymous);
		step.line("Utilisateur : " + meaning(got[1], adminResult), got[1] == user);
		step.line("Administrateur : " + meaning(got[2], adminResult), got[2] == admin);
		step.check(anonymous + ", " + user + ", " + admin, got[0] + ", " + got[1] + ", " + got[2],
				got[0] == anonymous && got[1] == user && got[2] == admin);
	}

	private static String meaning(int status, String result) {
		return "HTTP " + status + switch (status) {
			case 401 -> ", refusé (qui êtes-vous ?)";
			case 403 -> ", refusé (vous n'avez pas le bon rôle)";
			case 200, 404 -> ", autorisé (" + result + ")";
			case 0 -> ", pas de réponse";
			default -> "";
		};
	}

	/** Same header and claims, another signature */
	static String forge(String token) {
		int position = token.lastIndexOf('.') + 10;
		return token.substring(0, position) + (token.charAt(position) == 'A' ? 'B' : 'A') + token.substring(position + 1);
	}
}
