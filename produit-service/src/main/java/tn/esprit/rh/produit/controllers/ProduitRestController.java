package tn.esprit.rh.produit.controllers;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.dto.mapper.ProduitMapper;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.services.IProduitService;

import java.util.List;
import java.util.stream.Collectors;


@RestController
// every endpoint of this controller counts against the service's Rate Limiter; over the limit -> 429 (#36)
@RateLimiter(name = TooManyRequestsHandler.INSTANCE)
@Tag(name = "Gestion des produits")
@RequestMapping("/produit")
public class ProduitRestController {

	@Autowired
	IProduitService produitService;

	// http://localhost:8091/produit/retrieve-all-produits
	@GetMapping("/retrieve-all-produits")
	public List<ProduitDTO> getProduits() {
		return produitService.retrieveAllProduits()
				.stream()
				.map(ProduitMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8091/produit/retrieve-produit/8
	// 404 when it does not exist (the monolith answered 200 with an empty body): facture-service relies on it
	// through Feign to price invoice lines.
	@GetMapping("/retrieve-produit/{produit-id}")
	public ProduitDTO retrieveProduit(@PathVariable("produit-id") Long produitId) {
		return ProduitMapper.toDTO(RestPreconditions.requireFound(
				produitService.retrieveProduit(produitId), "Produit", produitId));
	}

	// http://localhost:8091/produit/add-produit
	@PostMapping("/add-produit")
	public ProduitDTO addProduit(@RequestBody ProduitDTO dto) {
		Produit saved = produitService.addProduit(ProduitMapper.toEntity(dto));
		return ProduitMapper.toDTO(saved);
	}

	// http://localhost:8091/produit/remove-produit/{produit-id}
	@DeleteMapping("/remove-produit/{produit-id}")
	public void removeProduit(@PathVariable("produit-id") Long produitId) {
		produitService.deleteProduit(produitId);
	}

	/*
	 * Loads the existing produit and copies only its scalar fields: the stock and
	 * categorie produit links are kept (the DTO does not carry them).
	 */
	// http://localhost:8091/produit/modify-produit
	@PutMapping("/modify-produit")
	public ProduitDTO modifyProduit(@RequestBody ProduitDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdProduit(), "idProduit");
		Produit existing = RestPreconditions.requireFound(produitService.retrieveProduit(id), "Produit", id);
		ProduitMapper.updateEntity(existing, dto);
		return ProduitMapper.toDTO(produitService.updateProduit(existing));
	}

	/*
	 * Si le responsable magasin souhaite modifier le stock du produit il peut
	 * le faire en l'affectant au stock en question
	 */
	// http://localhost:8091/produit/assignProduitToStock/1/5
	@PutMapping(value = "/assignProduitToStock/{idProduit}/{idStock}")
	public void assignProduitToStock(@PathVariable("idProduit") Long idProduit, @PathVariable("idStock") Long idStock) {
		produitService.assignProduitToStock(idProduit, idStock);
	}

}
