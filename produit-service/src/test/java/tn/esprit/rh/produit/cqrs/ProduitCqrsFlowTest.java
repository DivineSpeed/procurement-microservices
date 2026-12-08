package tn.esprit.rh.produit.cqrs;

import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import tn.esprit.rh.produit.cqrs.api.*;
import tn.esprit.rh.produit.cqrs.command.ProduitImporter;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.ProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CQRS end to end inside produit-service, over real HTTP with the REAL config file (config-repo/produit-service.yml:
 * Jackson, the 2-segment tracking processor, the timeouts): REST -> command -> ProduitAggregate -> event in the event
 * store -> asynchronous projection -> read model -> query -> REST.
 * Only differences with production: H2, Axon's embedded event store instead of Axon Server (test properties), the
 * shared readiness setting, and a Rate Limiter large enough for the many calls of these tests.
 * The command answers are 200 (not 202): read-your-writes waited for the projection.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/produit-service.yml",
		"spring.datasource.url=jdbc:h2:mem:cqrsflow;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"management.endpoint.health.probes.enabled=true",
		"resilience4j.ratelimiter.instances.produitApi.limit-for-period=1000"
})
class ProduitCqrsFlowTest {

	@Autowired
	private TestRestTemplate http;
	@Autowired
	private ProduitRepository produits;
	@Autowired
	private StockRepository stocks;
	@Autowired
	private CategorieProduitRepository categories;
	@Autowired
	private EventStore eventStore;
	@Autowired
	private ProduitImporter importer;

	private ProduitDTO create(String code, float prix) {
		ResponseEntity<ProduitDTO> created = http.postForEntity("/produit/add-produit",
				Map.of("codeProduit", code, "libelleProduit", "Ecran", "prix", prix), ProduitDTO.class);
		assertEquals(HttpStatus.OK, created.getStatusCode(), "projected within the timeout: 200, not 202");
		return created.getBody();
	}

	private ResponseEntity<String> put(String path, Object body) {
		return http.exchange(path, HttpMethod.PUT, body == null ? null : new HttpEntity<>(body), String.class);
	}

	private List<String> eventTypes(Long idProduit) {
		return eventStore.readEvents(String.valueOf(idProduit)).asStream()
				.map(EventMessage::getPayloadType).map(Class::getSimpleName).toList();
	}

	@Test
	void createModifyAssignAndDeleteThroughTheRestApi() {
		Stock stock = stocks.save(new Stock("Depot central", 100, 10));
		CategorieProduit categorie = new CategorieProduit();
		categorie.setCodeCategorie("C1");
		categorie = categories.save(categorie);

		ProduitDTO created = create("P-FLOW", 300f);
		assertNotNull(created.getIdProduit(), "id allocated by the server");
		assertNotNull(created.getDateCreation(), "date from the event");
		Long id = created.getIdProduit();
		assertEquals("P-FLOW", http.getForObject("/produit/retrieve-produit/" + id, ProduitDTO.class).getCodeProduit());

		assertEquals(HttpStatus.OK, put("/produit/assignProduitToStock/" + id + "/" + stock.getIdStock(), null).getStatusCode());
		assertEquals(HttpStatus.OK, put("/produit/assignProduitToCategorie/" + id + "/" + categorie.getIdCategorieProduit(), null).getStatusCode());

		// an unknown JSON field is ignored (Boot's ObjectMapper, JacksonConfig), as before #60
		ResponseEntity<String> modified = put("/produit/modify-produit", Map.of("idProduit", id, "codeProduit", "P-FLOW",
				"libelleProduit", "Ecran 27 pouces", "prix", 350, "champInconnu", "x"));
		assertEquals(HttpStatus.OK, modified.getStatusCode(), modified.getBody());

		Produit row = produits.findById(id).orElseThrow();
		assertEquals("Ecran 27 pouces", row.getLibelleProduit());
		assertEquals(stock.getIdStock(), row.getStock().getIdStock(), "stock kept by the modify");
		assertEquals(categorie.getIdCategorieProduit(), row.getCategorieProduit().getIdCategorieProduit(), "categorie kept");
		assertNotNull(row.getDateCreation(), "creation date kept");
		assertEquals(List.of("ProduitCreatedEvent", "ProduitAssignedToStockEvent", "ProduitAssignedToCategorieEvent",
				"ProduitUpdatedEvent"), eventTypes(id), "the aggregate's history in the event store");

		ResponseEntity<Void> removed = http.exchange("/produit/remove-produit/" + id, HttpMethod.DELETE, null, Void.class);
		assertEquals(HttpStatus.OK, removed.getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND,
				http.getForEntity("/produit/retrieve-produit/" + id, String.class).getStatusCode(),
				"read right after the delete: already gone (read-your-writes)");
	}

	@Test
	void refusedCommandsAnswer400Or404WithTheirCode() {
		ResponseEntity<String> noPrice = http.postForEntity("/produit/add-produit",
				Map.of("codeProduit", "P-0", "libelleProduit", "Sans prix"), String.class);
		assertEquals(HttpStatus.BAD_REQUEST, noPrice.getStatusCode());
		assertTrue(noPrice.getBody().contains("INVALID"), noPrice.getBody());

		ResponseEntity<String> unknown = put("/produit/modify-produit",
				Map.of("idProduit", 987654, "codeProduit", "X", "libelleProduit", "X", "prix", 1));
		assertEquals(HttpStatus.NOT_FOUND, unknown.getStatusCode());
		assertTrue(unknown.getBody().contains("NOT_FOUND"), unknown.getBody());

		Long id = create("P-REF", 10f).getIdProduit();
		ResponseEntity<String> noStock = put("/produit/assignProduitToStock/" + id + "/987654", null);
		assertEquals(HttpStatus.NOT_FOUND, noStock.getStatusCode());
		assertTrue(noStock.getBody().contains("REFERENCE_NOT_FOUND"), noStock.getBody());

		ResponseEntity<String> noId = put("/produit/modify-produit", Map.of("codeProduit", "X", "prix", 1));
		assertEquals(HttpStatus.BAD_REQUEST, noId.getStatusCode());
	}

	/** #62: /actuator/cqrs "replay" empties the read model and rebuilds it from the events: same rows afterwards. */
	@Test
	@SuppressWarnings("unchecked")
	void replayRebuildsTheSameReadModelFromTheEvents() throws InterruptedException {
		Stock stock = stocks.save(new Stock("Depot replay", 10, 1));
		Long id = create("P-REPLAY", 42f).getIdProduit();
		assertEquals(HttpStatus.OK, put("/produit/assignProduitToStock/" + id + "/" + stock.getIdStock(), null).getStatusCode());
		create("P-REPLAY-2", 43f);
		List<String> before = readModel();

		ResponseEntity<Map> replay = postReplay();

		assertEquals(HttpStatus.OK, replay.getStatusCode(), String.valueOf(replay.getBody()));
		long deadline = System.currentTimeMillis() + 15_000;
		Map<String, Object> status;
		do {
			Thread.sleep(200);
			status = http.getForObject("/actuator/cqrs", Map.class);
		} while (!rebuilt(status) && System.currentTimeMillis() < deadline);
		assertTrue(rebuilt(status), "replay not finished in 15 s: " + status);
		assertEquals(before, readModel(), "the events rebuild exactly the same read model");
	}

	/** The replay needs every segment on this instance: right after startup the 2 threads may still be claiming. */
	@SuppressWarnings("rawtypes")
	private ResponseEntity<Map> postReplay() throws InterruptedException {
		ResponseEntity<Map> answer = null;
		for (int attempt = 0; attempt < 30; attempt++) {
			answer = http.postForEntity("/actuator/cqrs", Map.of("action", "replay"), Map.class);
			if (answer.getStatusCode() != HttpStatus.CONFLICT) {
				return answer;
			}
			Thread.sleep(500);
		}
		return answer;
	}

	@SuppressWarnings("unchecked")
	private static boolean rebuilt(Map<String, Object> status) {
		List<Map<String, Object>> claimed = (List<Map<String, Object>>) status.get("claimedHere");
		return Boolean.FALSE.equals(status.get("replaying")) && claimed.size() == 2
				&& claimed.stream().allMatch(s -> Boolean.TRUE.equals(s.get("caughtUp")));
	}

	/** Every read-model row as text: id, values, links, dates (as stored). */
	private List<String> readModel() {
		return produits.findAll().stream()
				.sorted(java.util.Comparator.comparing(Produit::getIdProduit))
				.map(p -> p.getIdProduit() + "|" + p.getCodeProduit() + "|" + p.getLibelleProduit() + "|" + p.getPrix()
						+ "|" + (p.getStock() == null ? null : p.getStock().getIdStock())
						+ "|" + (p.getCategorieProduit() == null ? null : p.getCategorieProduit().getIdCategorieProduit())
						+ "|" + (p.getDateCreation() == null ? null : p.getDateCreation().getTime())
						+ "|" + (p.getDateDerniereModification() == null ? null : p.getDateDerniereModification().getTime()))
				.toList();
	}

	@Test
	void aProduitFromBeforeCqrsIsImportedOnceThenAcceptsCommands() {
		Produit legacy = new Produit();
		legacy.setIdProduit(500L);
		legacy.setCodeProduit("OLD-500");
		legacy.setLibelleProduit("Ancien");
		legacy.setPrix(12f);
		produits.save(legacy);

		assertEquals(1, importer.importLegacyProduits());
		assertEquals(0, importer.importLegacyProduits(), "idempotent: already event-sourced");
		assertEquals(List.of("ProduitImportedEvent"), eventTypes(500L));

		ResponseEntity<String> modified = put("/produit/modify-produit",
				Map.of("idProduit", 500, "codeProduit", "OLD-500", "libelleProduit", "Ancien", "prix", 15));
		assertEquals(HttpStatus.OK, modified.getStatusCode(), modified.getBody());
		assertEquals(15f, produits.findById(500L).orElseThrow().getPrix(), 0.001f);
	}
}
