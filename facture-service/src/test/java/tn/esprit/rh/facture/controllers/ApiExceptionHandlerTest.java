package tn.esprit.rh.facture.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import tn.esprit.rh.facture.exceptions.BadRequestException;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.exceptions.NotFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #71: the business errors keep their status and now carry their message (the front shows it). */
class ApiExceptionHandlerTest {

	private final ApiExceptionHandler handler = new ApiExceptionHandler();

	@Test
	void badRequestCarriesItsReason() {
		ProblemDetail p = handler.badRequest(new BadRequestException("fournisseurId is required"));

		assertEquals(400, p.getStatus());
		assertEquals("fournisseurId is required", p.getDetail());
		assertEquals("Invalid invoice", p.getTitle());
	}

	@Test
	void notFoundNamesTheMissingReference() {
		ProblemDetail p = handler.notFound(new NotFoundException("Produit", 42L));

		assertEquals(404, p.getStatus());
		assertEquals("Produit 42 not found", p.getDetail());
	}

	@Test
	void unavailableNamesTheService() {
		ProblemDetail p = handler.unavailable(new DependencyUnavailableException("operateur-service", null));

		assertEquals(503, p.getStatus());
		assertEquals("operateur-service", p.getProperties().get("service"));
		assertEquals("operateur-service unavailable (?), try again later", p.getDetail());
	}
}
