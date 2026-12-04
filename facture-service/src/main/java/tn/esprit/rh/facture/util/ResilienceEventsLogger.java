package tn.esprit.rh.facture.util;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Writes the Resilience4j events in the service log (Resilience4j does not log them by default), so the demo shows
 * them as they happen:
 *   RETRY produitService: attempt 1 failed (...), retrying in 500 ms
 *   CIRCUIT produitService: CLOSED -> OPEN
 * The same events are also served by /actuator/retryevents and /actuator/circuitbreakerevents.
 * Spring Boot's Resilience4j auto-configuration attaches every RegistryEventConsumer bean to its registry.
 */
@Configuration
@Log4j2
public class ResilienceEventsLogger {

	@Bean
	public RegistryEventConsumer<Retry> retryEventsLogger() {
		return new RegistryEventConsumer<>() {
			@Override
			public void onEntryAddedEvent(EntryAddedEvent<Retry> e) {
				Retry retry = e.getAddedEntry();
				retry.getEventPublisher()
						.onRetry(ev -> log.warn("RETRY {}: attempt {} failed ({}), retrying in {} ms", ev.getName(),
								ev.getNumberOfRetryAttempts(), ev.getLastThrowable(), ev.getWaitInterval().toMillis()))
						.onError(ev -> log.warn("RETRY {}: gave up after {} attempt(s) ({})", ev.getName(),
								ev.getNumberOfRetryAttempts(), ev.getLastThrowable()));
			}

			@Override
			public void onEntryRemovedEvent(EntryRemovedEvent<Retry> e) { }

			@Override
			public void onEntryReplacedEvent(EntryReplacedEvent<Retry> e) { }
		};
	}

	@Bean
	public RegistryEventConsumer<CircuitBreaker> circuitBreakerEventsLogger() {
		return new RegistryEventConsumer<>() {
			@Override
			public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> e) {
				CircuitBreaker cb = e.getAddedEntry();
				cb.getEventPublisher()
						.onStateTransition(ev -> log.warn("CIRCUIT {}: {} -> {}", ev.getCircuitBreakerName(),
								ev.getStateTransition().getFromState(), ev.getStateTransition().getToState()))
						.onCallNotPermitted(ev -> log.warn("CIRCUIT {}: OPEN, call refused without contacting the service",
								ev.getCircuitBreakerName()));
			}

			@Override
			public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> e) { }

			@Override
			public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> e) { }
		};
	}
}
