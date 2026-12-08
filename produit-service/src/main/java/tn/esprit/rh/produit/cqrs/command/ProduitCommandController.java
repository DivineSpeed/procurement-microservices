package tn.esprit.rh.produit.cqrs.command;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.produit.controllers.RestPreconditions;
import tn.esprit.rh.produit.controllers.TooManyRequestsHandler;
import tn.esprit.rh.produit.cqrs.api.*;
import tn.esprit.rh.produit.dto.ProduitDTO;

import java.util.Optional;

/**
 * CQRS, command side of the produit REST API: same paths as before CQRS (front, Postman, seed script unchanged),
 * but every write is now a command sent to ProduitAggregate through Axon (CommandGateway); nothing here touches the
 * database except the id sequence. Answers once the projection has applied the change (ReadYourWrites):
 * 200 with the produit as the read model holds it, or 202 Accepted if the projection is late (> 5 s).
 * Errors: 400 (rule broken, id missing), 404 (unknown/deleted produit, unknown stock/categorie): CqrsExceptionHandler.
 */
@RestController
// same Rate Limiter as every business endpoint of the service (#36)
@RateLimiter(name = TooManyRequestsHandler.INSTANCE)
@Tag(name = "Produits - commandes (CQRS)")
@RequestMapping("/produit")
@RequiredArgsConstructor
public class ProduitCommandController {

	private final ReadYourWrites readYourWrites;
	private final ProduitIdAllocator ids;

	// http://localhost:8091/produit/add-produit
	@Operation(summary = "CreateProduitCommand; id allocated by the server, dates from the event")
	@PostMapping("/add-produit")
	public ResponseEntity<ProduitDTO> addProduit(@RequestBody ProduitDTO dto) {
		long id = ids.next();
		CreateProduitCommand command = new CreateProduitCommand(id, dto.getCodeProduit(), dto.getLibelleProduit(),
				dto.getPrix());
		return answer(readYourWrites.send(id, command), accepted(id, dto));
	}

	// http://localhost:8091/produit/modify-produit   (stock and categorie are kept)
	@Operation(summary = "UpdateProduitCommand: code, libelle, prix")
	@PutMapping("/modify-produit")
	public ResponseEntity<ProduitDTO> modifyProduit(@RequestBody ProduitDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdProduit(), "idProduit");
		UpdateProduitCommand command = new UpdateProduitCommand(id, dto.getCodeProduit(), dto.getLibelleProduit(),
				dto.getPrix());
		return answer(readYourWrites.send(id, command), accepted(id, dto));
	}

	// http://localhost:8091/produit/remove-produit/{produit-id}
	@Operation(summary = "DeleteProduitCommand")
	@DeleteMapping("/remove-produit/{produit-id}")
	public ResponseEntity<Void> removeProduit(@PathVariable("produit-id") Long produitId) {
		return done(readYourWrites.send(produitId, new DeleteProduitCommand(produitId)));
	}

	// http://localhost:8091/produit/assignProduitToStock/1/5
	@Operation(summary = "AssignProduitToStockCommand (the stock must exist)")
	@PutMapping("/assignProduitToStock/{idProduit}/{idStock}")
	public ResponseEntity<Void> assignProduitToStock(@PathVariable("idProduit") Long idProduit,
													 @PathVariable("idStock") Long idStock) {
		return done(readYourWrites.send(idProduit, new AssignProduitToStockCommand(idProduit, idStock)));
	}

	// http://localhost:8091/produit/assignProduitToCategorie/1/2   (new in #61)
	@Operation(summary = "AssignProduitToCategorieCommand (the categorie must exist)")
	@PutMapping("/assignProduitToCategorie/{idProduit}/{idCategorieProduit}")
	public ResponseEntity<Void> assignProduitToCategorie(@PathVariable("idProduit") Long idProduit,
														 @PathVariable("idCategorieProduit") Long idCategorieProduit) {
		return done(readYourWrites.send(idProduit, new AssignProduitToCategorieCommand(idProduit, idCategorieProduit)));
	}

	/** 202: the command is accepted and stored, the read model will follow; the body says what was accepted
	 *  (with the id, which the seed script and Postman need). */
	private static ProduitDTO accepted(long id, ProduitDTO sent) {
		return new ProduitDTO(id, sent.getCodeProduit(), sent.getLibelleProduit(), sent.getPrix(), null, null);
	}

	private static ResponseEntity<ProduitDTO> answer(Optional<ProduitChange> change, ProduitDTO acceptedBody) {
		return change.map(c -> ResponseEntity.ok(c.produit()))
				.orElseGet(() -> ResponseEntity.accepted().body(acceptedBody));
	}

	private static ResponseEntity<Void> done(Optional<ProduitChange> change) {
		return change.isPresent() ? ResponseEntity.ok().build() : ResponseEntity.accepted().build();
	}
}
