package tn.esprit.rh.produit.cqrs;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import tn.esprit.rh.produit.cqrs.api.*;
import tn.esprit.rh.produit.dto.ProduitDTO;

import java.time.Instant;
import java.util.Date;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every command, event and query goes through Axon's Jackson serializer (Axon Server stores the events as JSON and
 * carries commands/queries between the instances): each one must come back equal from its JSON. Same builder as the
 * application's ObjectMapper (JacksonConfig) without Boot's customizers.
 */
class ApiJsonRoundTripTest {

	private static final ObjectMapper JSON = Jackson2ObjectMapperBuilder.json().build();
	private static final Instant T = Instant.parse("2026-11-26T10:15:30Z");

	static Stream<Object> messages() {
		return Stream.of(
				new CreateProduitCommand(7L, "P-7", "Ecran", 300f),
				new UpdateProduitCommand(7L, "P-7", "Ecran 27", 350.5f),
				new DeleteProduitCommand(7L),
				new AssignProduitToStockCommand(7L, 3L),
				new AssignProduitToCategorieCommand(7L, 2L),
				new ImportProduitCommand(7L, "OLD", "Ancien", 0f, null, 2L, T, null),
				new ProduitCreatedEvent(7L, "P-7", "Ecran", 300f),
				new ProduitUpdatedEvent(7L, "P-7", "Ecran 27", 350.5f),
				new ProduitDeletedEvent(7L),
				new ProduitAssignedToStockEvent(7L, 3L),
				new ProduitAssignedToCategorieEvent(7L, 2L),
				new ProduitImportedEvent(7L, "OLD", "Ancien", 0f, 3L, null, T, T),
				new FindAllProduitsQuery(),
				new FindProduitByIdQuery(7L),
				new WatchProduitQuery(7L));
	}

	@ParameterizedTest
	@MethodSource("messages")
	void survivesItsJson(Object message) throws Exception {
		String json = JSON.writeValueAsString(message);

		assertEquals(message, JSON.readValue(json, message.getClass()), json);
	}

	@Test
	void produitChangeSurvivesItsJson() throws Exception {
		// ProduitDTO (Lombok, no equals): compared field by field
		ProduitDTO dto = new ProduitDTO(7L, "P-7", "Ecran", 300f, Date.from(T), Date.from(T));
		// #71: the read model's stock/categorie travel with the update (read-your-writes answer of the assign commands)
		dto.setIdCategorieProduit(3L);
		dto.setLibelleCategorie("Informatique");
		dto.setIdStock(6L);
		dto.setLibelleStock("Depot");
		String json = JSON.writeValueAsString(new ProduitChange(7L, "cmd-1", dto));

		ProduitChange back = JSON.readValue(json, ProduitChange.class);

		assertEquals(7L, back.idProduit());
		assertEquals("cmd-1", back.correlationId());
		assertEquals("P-7", back.produit().getCodeProduit());
		assertEquals(Date.from(T), back.produit().getDateCreation());
		assertEquals(3L, back.produit().getIdCategorieProduit());
		assertEquals("Informatique", back.produit().getLibelleCategorie());
		assertEquals(6L, back.produit().getIdStock());
		assertEquals("Depot", back.produit().getLibelleStock());
	}
}
