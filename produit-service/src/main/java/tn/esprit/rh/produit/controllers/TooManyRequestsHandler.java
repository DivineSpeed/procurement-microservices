package tn.esprit.rh.produit.controllers;

import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Duration;

/**
 * Rate Limiter answer (#36): when produit-service's API is over its limit (resilience4j.ratelimiter.instances.produitApi
 * in config-repo/produit-service.yml), the @RateLimiter aspect refuses the call with RequestNotPermitted, before the
 * controller runs. Translated here into the HTTP answer a client can act on:
 *   429 Too Many Requests + Retry-After (seconds until the permits are refilled) + an RFC 7807 problem body.
 * A 500 would be wrong: nothing is broken, the client is just too fast.
 */
@RestControllerAdvice
@Log4j2
public class TooManyRequestsHandler {

	/** The one Rate Limiter instance protecting the business API (produit, stock, categorie controllers). */
	public static final String INSTANCE = "produitApi";

	private final RateLimiterRegistry rateLimiters;

	public TooManyRequestsHandler(RateLimiterRegistry rateLimiters) {
		this.rateLimiters = rateLimiters;
	}

	@ExceptionHandler(RequestNotPermitted.class)
	public ResponseEntity<ProblemDetail> tooManyRequests(RequestNotPermitted e, HttpServletRequest request) {
		long retryAfter = retryAfterSeconds();
		log.warn("RATE LIMIT {}: {} {} refused (429, retry after {} s)", INSTANCE, request.getMethod(),
				request.getRequestURI(), retryAfter);
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
				"produit-service receives too many requests, retry after " + retryAfter + " s");
		body.setTitle("Too Many Requests");
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter))
				.body(body);
	}

	/** Retry-After takes whole seconds: the refresh period (1 s) rounded up, at least 1. Read from the live config. */
	private long retryAfterSeconds() {
		Duration period = rateLimiters.rateLimiter(INSTANCE).getRateLimiterConfig().getLimitRefreshPeriod();
		return Math.max(1, (period.toMillis() + 999) / 1000);
	}
}
