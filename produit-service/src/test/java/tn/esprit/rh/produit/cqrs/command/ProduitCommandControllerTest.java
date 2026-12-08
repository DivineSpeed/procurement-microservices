package tn.esprit.rh.produit.cqrs.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.produit.cqrs.api.*;
import tn.esprit.rh.produit.dto.ProduitDTO;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** REST -> command mapping of the CQRS produit endpoints, and their answer: 200 once projected, else 202. */
@ExtendWith(MockitoExtension.class)
class ProduitCommandControllerTest {

	@Mock
	private ReadYourWrites readYourWrites;
	@Mock
	private ProduitIdAllocator ids;

	@InjectMocks
	private ProduitCommandController controller;

	private static Optional<ProduitChange> projected(ProduitDTO dto) {
		return Optional.of(new ProduitChange(dto == null ? null : dto.getIdProduit(), "cmd-1", dto));
	}

	@Test
	void addProduitSendsCreateWithAnAllocatedIdAndAnswersTheReadModel() {
		ProduitDTO inReadModel = new ProduitDTO(42L, "P-42", "Ecran", 300f, null, null);
		when(ids.next()).thenReturn(42L);
		when(readYourWrites.send(42L, new CreateProduitCommand(42L, "P-42", "Ecran", 300f)))
				.thenReturn(projected(inReadModel));

		// the client's id and dates are ignored: the server allocates the id, the event gives the dates
		ResponseEntity<ProduitDTO> answer = controller.addProduit(new ProduitDTO(999L, "P-42", "Ecran", 300f, null, null));

		assertEquals(HttpStatus.OK, answer.getStatusCode());
		assertSame(inReadModel, answer.getBody());
	}

	@Test
	void addProduitNotProjectedInTimeAnswers202WithTheAllocatedId() {
		when(ids.next()).thenReturn(42L);
		when(readYourWrites.send(eq(42L), any())).thenReturn(Optional.empty());

		ResponseEntity<ProduitDTO> answer = controller.addProduit(new ProduitDTO(null, "P-42", "Ecran", 300f, null, null));

		assertEquals(HttpStatus.ACCEPTED, answer.getStatusCode());
		assertEquals(42L, answer.getBody().getIdProduit(), "the seed script and Postman read the new id");
	}

	@Test
	void modifyProduitSendsUpdate() {
		ProduitDTO inReadModel = new ProduitDTO(5L, "P-5", "Ecran 27", 350f, null, null);
		when(readYourWrites.send(5L, new UpdateProduitCommand(5L, "P-5", "Ecran 27", 350f)))
				.thenReturn(projected(inReadModel));

		ResponseEntity<ProduitDTO> answer = controller.modifyProduit(new ProduitDTO(5L, "P-5", "Ecran 27", 350f, null, null));

		assertEquals(HttpStatus.OK, answer.getStatusCode());
		assertEquals("Ecran 27", answer.getBody().getLibelleProduit());
	}

	@Test
	void modifyProduitWithoutIdIs400AndSendsNothing() {
		ProduitDTO dto = new ProduitDTO(null, "P", "X", 1f, null, null);

		ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.modifyProduit(dto));

		assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
		verifyNoInteractions(readYourWrites, ids);
	}

	@Test
	void removeAndAssignSendTheirCommands() {
		when(readYourWrites.send(eq(5L), any())).thenReturn(projected(null));

		assertEquals(HttpStatus.OK, controller.removeProduit(5L).getStatusCode());
		assertEquals(HttpStatus.OK, controller.assignProduitToStock(5L, 3L).getStatusCode());
		assertEquals(HttpStatus.OK, controller.assignProduitToCategorie(5L, 2L).getStatusCode());

		verify(readYourWrites).send(5L, new DeleteProduitCommand(5L));
		verify(readYourWrites).send(5L, new AssignProduitToStockCommand(5L, 3L));
		verify(readYourWrites).send(5L, new AssignProduitToCategorieCommand(5L, 2L));
	}

	@Test
	void removeNotProjectedInTimeAnswers202() {
		when(readYourWrites.send(eq(5L), any())).thenReturn(Optional.empty());

		assertEquals(HttpStatus.ACCEPTED, controller.removeProduit(5L).getStatusCode());
	}
}
