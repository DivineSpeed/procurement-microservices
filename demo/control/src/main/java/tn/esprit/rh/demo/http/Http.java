package tn.esprit.rh.demo.http;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;

/** HTTP calls that do not throw on a 4xx/5xx or a dead service: the demo shows those answers. */
@Component
public class Http {

	/** status 0 = no answer (refused, timeout), error says why; json is never null (MissingNode if not JSON) */
	public record Answer(int status, long ms, JsonNode json, String body, Map<String, String> headers, String error) {
		public boolean ok() {
			return status >= 200 && status < 300;
		}
	}

	private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(2)).build();
	private final ObjectMapper mapper;

	public Http(ObjectMapper mapper) {
		this.mapper = mapper;
	}

	public Answer get(String url, Duration timeout) {
		return call("GET", url, null, Map.of(), timeout);
	}

	/** body: an object (sent as JSON), a String (sent as it is), or null */
	public Answer call(String method, String url, Object body, Map<String, String> headers, Duration timeout) {
		long start = System.nanoTime();
		try {
			HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(timeout)
					.header("Accept", "application/json, */*"); // */*: /actuator/prometheus has no JSON (406)
			if (body != null && !headers.containsKey("Content-Type")) {
				request.header("Content-Type", "application/json");
			}
			headers.forEach(request::header);
			request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
					: HttpRequest.BodyPublishers.ofString(
							body instanceof String text ? text : mapper.writeValueAsString(body)));
			HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
			Map<String, String> received = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
			response.headers().map().forEach((name, values) -> received.put(name, String.join(", ", values)));
			return new Answer(response.statusCode(), elapsed(start), parse(response.body()), response.body(), received, "");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return noAnswer(start, e);
		} catch (IOException e) {
			return noAnswer(start, e);
		}
	}

	private static Answer noAnswer(long start, Exception e) {
		String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
		return new Answer(0, elapsed(start), MissingNode.getInstance(), "", Map.of(), reason);
	}

	private JsonNode parse(String body) {
		try {
			return body.isBlank() ? MissingNode.getInstance() : mapper.readTree(body);
		} catch (IOException e) {
			return MissingNode.getInstance();
		}
	}

	private static long elapsed(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}
}
