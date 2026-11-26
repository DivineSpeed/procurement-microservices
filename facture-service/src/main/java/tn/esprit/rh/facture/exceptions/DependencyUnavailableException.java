package tn.esprit.rh.facture.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * A service facture-service depends on cannot answer right now (down, too slow, broken, circuit open), after the
 * retries. Spring MVC answers 503 Service Unavailable: "try again later", not a bug of ours (was a 500).
 * The business fallbacks (#35) catch it to keep working in degraded mode.
 */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class DependencyUnavailableException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	private final String service;

	public DependencyUnavailableException(String service, Throwable cause) {
		super(service + " unavailable (" + (cause == null ? "?" : cause.getClass().getSimpleName()) + "), try again later", cause);
		this.service = service;
	}

	public String getService() {
		return service;
	}
}
