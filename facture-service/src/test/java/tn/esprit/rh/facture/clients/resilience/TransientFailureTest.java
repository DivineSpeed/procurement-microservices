package tn.esprit.rh.facture.clients.resilience;

import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.apache.hc.client5.http.ConnectTimeoutException;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which failures are retried (TransientFailure is the retry-exception-predicate of every Retry instance). */
class TransientFailureTest {

	private final TransientFailure transientFailure = new TransientFailure();
	private final Request request = Request.create(Request.HttpMethod.GET, "http://produit-service/produit/retrieve-produit/1",
			Collections.emptyMap(), null, StandardCharsets.UTF_8, null);

	private FeignException status(int code) {
		return FeignException.errorStatus("ProduitClient#retrieveProduit(Long)",
				feign.Response.builder().status(code).reason("x").request(request).headers(Collections.emptyMap()).build());
	}

	private RetryableException ioError(Exception cause) {
		return new RetryableException(-1, cause.getMessage(), Request.HttpMethod.GET, cause, (Long) null, request);
	}

	@Test
	void connectionProblemsAreRetried() {
		assertTrue(transientFailure.test(ioError(new ConnectException("Connection refused"))));
	}

	@Test
	void connectTimeoutIsRetried() {
		// seen live: a stopped service on 192.168.244.1 does not refuse, packets are dropped -> connect timeout.
		// The request was never sent, so retrying is safe (HttpClient's ConnectTimeoutException extends SocketTimeoutException)
		assertTrue(transientFailure.test(ioError(new ConnectTimeoutException("Connect timed out"))));
	}

	@Test
	void readTimeoutIsNotRetried() {
		assertFalse(transientFailure.test(ioError(new SocketTimeoutException("Read timed out"))));
	}

	@Test
	void temporaryHttpStatusesAreRetried() {
		assertTrue(transientFailure.test(status(503)));
		assertTrue(transientFailure.test(status(502)));
		assertTrue(transientFailure.test(status(504)));
		assertTrue(transientFailure.test(status(429)));
	}

	@Test
	void wrongRequestsAndServerErrorsAreNotRetried() {
		assertFalse(transientFailure.test(status(404)));
		assertFalse(transientFailure.test(status(400)));
		assertFalse(transientFailure.test(status(500)));
		assertFalse(transientFailure.test(new IllegalStateException("bug")));
	}
}
