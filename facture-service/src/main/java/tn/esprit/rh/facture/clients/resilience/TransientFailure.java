package tn.esprit.rh.facture.clients.resilience;

import feign.FeignException;
import feign.RetryableException;
import org.apache.hc.client5.http.ConnectTimeoutException;

import java.net.SocketTimeoutException;
import java.util.function.Predicate;

/**
 * Which failures of a remote call are worth retrying (resilience4j.retry ... retry-exception-predicate).
 * Retry only what can succeed a moment later:
 *  - the connection could not be made (refused, reset, or no answer within the connect timeout: host restarting or
 *    unreachable): the request never reached the service, so a new attempt is safe (Feign RetryableException);
 *  - 503 (no instance in Eureka / overloaded), 502, 504 (proxy or upstream errors), 429 (rate limited).
 * Not retried: a READ timeout (the service received the request and is slow: three attempts would triple the load on
 * it, the Circuit Breaker handles it), 4xx such as 404/400 (the request itself is wrong), 500 (usually repeats).
 * Careful: Apache HttpClient's ConnectTimeoutException EXTENDS SocketTimeoutException, so "is it a timeout?" is not
 * enough to tell a connect timeout (retry) from a read timeout (do not retry).
 */
public class TransientFailure implements Predicate<Throwable> {

	@Override
	public boolean test(Throwable t) {
		if (t instanceof RetryableException) {
			return !isReadTimeout(t.getCause());
		}
		return t instanceof FeignException.ServiceUnavailable
				|| t instanceof FeignException.BadGateway
				|| t instanceof FeignException.GatewayTimeout
				|| t instanceof FeignException.TooManyRequests;
	}

	private static boolean isReadTimeout(Throwable cause) {
		return cause instanceof SocketTimeoutException && !(cause instanceof ConnectTimeoutException);
	}
}
