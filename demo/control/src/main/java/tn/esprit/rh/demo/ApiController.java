package tn.esprit.rh.demo;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.rh.demo.live.EventHub;
import tn.esprit.rh.demo.overview.Overview;
import tn.esprit.rh.demo.overview.ResilienceConfig;
import tn.esprit.rh.demo.run.RunService;

import java.util.Map;

/** What the React console calls. */
@RestController
@RequestMapping("/api")
public class ApiController {

	private final EventHub hub;
	private final RunService runs;
	private final Overview overview;
	private final ResilienceConfig resilienceConfig;

	public ApiController(EventHub hub, RunService runs, Overview overview, ResilienceConfig resilienceConfig) {
		this.hub = hub;
		this.runs = runs;
		this.overview = overview;
		this.resilienceConfig = resilienceConfig;
	}

	@GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter stream() {
		return hub.connect();
	}

	@GetMapping("/overview")
	public Overview.Content overview() {
		return overview.read();
	}

	/** Resilience4j's settings, as the Config Server serves them */
	@GetMapping("/resilience")
	public ResilienceConfig.Content resilience() {
		return resilienceConfig.read();
	}

	/**
	 * Starts an action; its steps arrive on the stream. The X-Demo-Console header is required: another web site open
	 * in the same browser cannot send it without a CORS preflight, which is refused here.
	 */
	@PostMapping("/runs/{action}")
	public ResponseEntity<Map<String, String>> run(@PathVariable String action,
			@RequestHeader(name = "X-Demo-Console", required = false) String console) {
		if (console == null) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("erreur", "console uniquement"));
		}
		return switch (runs.start(action)) {
			case YES -> ResponseEntity.accepted().body(Map.of("action", action));
			case BUSY -> ResponseEntity.status(HttpStatus.CONFLICT)
					.body(Map.of("erreur", "une démonstration est déjà en cours"));
			case UNKNOWN_ACTION -> ResponseEntity.status(HttpStatus.NOT_FOUND)
					.body(Map.of("erreur", "action inconnue"));
		};
	}
}
