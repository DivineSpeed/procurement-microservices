package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.live.EurekaRegistry;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** A request's trace: its id is chosen here (W3C traceparent header), then its spans are read back from Zipkin. */
@Component
class Traces {

	private static final SecureRandom RANDOM = new SecureRandom();

	private final Http http;
	private final EurekaRegistry eureka;
	private final String zipkin;

	Traces(Http http, EurekaRegistry eureka, DemoProperties properties) {
		this.http = http;
		this.eureka = eureka;
		this.zipkin = properties.zipkinUrl();
	}

	static String newId() {
		return hex(16);
	}

	/** The header that gives a request its trace id */
	static Map<String, String> header(String traceId) {
		return Map.of("traceparent", "00-" + traceId + "-" + hex(8) + "-01");
	}

	private static String hex(int bytes) {
		byte[] random = new byte[bytes];
		RANDOM.nextBytes(random);
		return HexFormat.of().formatHex(random);
	}

	/** Each service sends its spans about every second: the trace is complete when its size stops changing */
	Step.Trace read(RunContext context, RunContext.StepHandle step, String traceId) throws Exception {
		int[] seen = {0, 0}; // size, times it did not change
		List<JsonNode> spans = new ArrayList<>();
		context.waitFor(step, Duration.ofSeconds(25), () -> {
			Http.Answer answer = http.get(zipkin + "/api/v2/trace/" + traceId, Duration.ofSeconds(5));
			if (answer.status() == 0) {
				return "Zipkin ne répond pas";
			}
			spans.clear();
			if (answer.ok()) {
				answer.json().forEach(spans::add);
			}
			seen[1] = !spans.isEmpty() && spans.size() == seen[0] ? seen[1] + 1 : 0;
			seen[0] = spans.size();
			return seen[1] >= 2 ? null : "les services envoient leurs opérations à Zipkin (" + spans.size() + " reçues)";
		});
		return new Step.Trace(traceId, spans(spans, instances()));
	}

	/** Address of an instance -> its port, to tell the two produit-service instances apart */
	private Map<String, Integer> instances() {
		Map<String, Integer> ports = new HashMap<>();
		List<EurekaRegistry.Service> services = eureka.services();
		if (services != null) {
			services.forEach(service -> service.instances().forEach(i -> ports.put(i.address(), i.port())));
		}
		return ports;
	}

	/** Parents before their children, in time order */
	static List<Step.Span> spans(List<JsonNode> all, Map<String, Integer> ports) {
		Map<String, List<JsonNode>> children = new HashMap<>();
		List<String> ids = all.stream().map(span -> span.path("id").asText()).toList();
		List<JsonNode> roots = new ArrayList<>();
		long start = Long.MAX_VALUE;
		for (JsonNode span : all.stream().sorted(Comparator.comparingLong(s -> s.path("timestamp").asLong())).toList()) {
			start = Math.min(start, span.path("timestamp").asLong());
			String parent = span.path("parentId").asText("");
			if (ids.contains(parent)) {
				children.computeIfAbsent(parent, key -> new ArrayList<>()).add(span);
			} else {
				roots.add(span);
			}
		}
		List<Step.Span> result = new ArrayList<>();
		for (JsonNode root : roots) {
			add(result, root, 0, start, children, ports);
		}
		return result;
	}

	private static void add(List<Step.Span> result, JsonNode span, int depth, long start,
							Map<String, List<JsonNode>> children, Map<String, Integer> ports) {
		String name = span.path("name").asText();
		// Axon's own details: one line for the query is enough
		if (name.equals("querybus.query") || name.contains("$$")) {
			return;
		}
		result.add(new Step.Span(span.path("localEndpoint").path("serviceName").asText(), label(span, ports), depth,
				(span.path("timestamp").asLong() - start) / 1000, Math.max(1, span.path("duration").asLong() / 1000),
				error(span.path("tags"))));
		for (JsonNode child : children.getOrDefault(span.path("id").asText(), List.of())) {
			add(result, child, depth + 1, start, children, ports);
		}
	}

	/** In plain words; null if it went well. A call that got an HTTP error has no "error" tag, only its status. */
	private static String error(JsonNode tags) {
		if (tags.has("error")) {
			return Resilience.reason(tags.path("error").asText());
		}
		// not a number for a call without any answer
		int status = tags.path("http.status_code").asInt(0);
		if (status < 400) {
			return null;
		}
		return status == 503 ? Resilience.reason("[503") : "HTTP " + status;
	}

	/** What a span is, in plain words */
	private static String label(JsonNode span, Map<String, Integer> ports) {
		String service = span.path("localEndpoint").path("serviceName").asText();
		JsonNode tags = span.path("tags");
		String kind = span.path("kind").asText("");
		String client = tags.path("clientName").asText("");
		if (!client.isEmpty()) {
			String target = client.substring(client.lastIndexOf('.') + 1).replace("Client", "").toLowerCase();
			return "Feign : appel de " + target + "-service";
		}
		if (span.path("name").asText().startsWith("querybus")) {
			return "Axon : requête CQRS";
		}
		if (kind.equals("CLIENT") && tags.has("spring.cloud.gateway.route.id")) {
			return "Route vers " + tags.path("spring.cloud.gateway.route.id").asText();
		}
		if (kind.equals("SERVER")) {
			Integer port = ports.get(span.path("localEndpoint").path("ipv4").asText());
			return service + (port != null && service.equals("produit-service") ? " (" + port + ")" : "");
		}
		return span.path("name").asText();
	}

	static long services(Step.Trace trace) {
		return trace.spans().stream().map(Step.Span::service).distinct().count();
	}
}
