package tn.esprit.rh.demo.overview;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.live.EurekaRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The System overview screen. Each part is read on its own: one that fails shows its error, the others stay. */
@Component
public class Overview {

	/** Either data or error */
	public record Part<T>(T data, String error) {
	}

	public record Route(String id, String uri, List<String> paths) {
	}

	public record Content(Part<List<EurekaRegistry.Service>> services, Part<List<Route>> routes,
						  Part<List<Databases.Database>> databases) {
	}

	private static final Pattern PATHS = Pattern.compile("Paths: \\[([^]]*)]");

	private final EurekaRegistry eureka;
	private final GatewayClient gateway;
	private final Databases databases;

	public Overview(EurekaRegistry eureka, GatewayClient gateway, Databases databases) {
		this.eureka = eureka;
		this.gateway = gateway;
		this.databases = databases;
	}

	public Content read() {
		return new Content(part(this::services), part(this::routes), part(databases::read));
	}

	private List<EurekaRegistry.Service> services() {
		List<EurekaRegistry.Service> services = eureka.services();
		if (services == null) {
			throw new IllegalStateException("Eureka ne répond pas");
		}
		return services;
	}

	private List<Route> routes() {
		Http.Answer answer = gateway.get(GatewayClient.Role.ADMIN, "/actuator/gateway/routes");
		if (!answer.ok()) {
			throw new IllegalStateException("La Gateway ne répond pas (HTTP " + answer.status() + ")");
		}
		return parseRoutes(answer.json());
	}

	static List<Route> parseRoutes(JsonNode json) {
		List<Route> routes = new ArrayList<>();
		for (JsonNode route : json) {
			Matcher paths = PATHS.matcher(route.path("predicate").asText());
			routes.add(new Route(route.path("route_id").asText(), route.path("uri").asText(),
					paths.find() ? List.of(paths.group(1).split(",\\s*")) : List.of()));
		}
		return routes;
	}

	private static <T> Part<T> part(Supplier<T> read) {
		try {
			return new Part<>(read.get(), null);
		} catch (RuntimeException e) {
			return new Part<>(null, e.getMessage());
		}
	}
}
