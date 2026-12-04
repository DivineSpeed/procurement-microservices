package tn.esprit.rh.facture.exceptions;

/**
 * A dependency answered 200 but with a payload we cannot use (failure scenario "incorrect response", #37): e.g. a
 * produit without a price or with a price <= 0, or another produit than the one asked for. Pricing an invoice with
 * it would silently produce wrong amounts, so it is treated as a broken dependency:
 *  - thrown INSIDE the Circuit Breaker, so it counts as a failure (repeated incorrect answers open the circuit);
 *  - not retried (TransientFailure): the same request would get the same wrong answer;
 *  - then, like any failure, DependencyUnavailableException -> the invoice is accepted EN_ATTENTE (fallback #35).
 */
public class IncorrectResponseException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public IncorrectResponseException(String service, String problem) {
		super(service + " answered an incorrect response: " + problem);
	}
}
