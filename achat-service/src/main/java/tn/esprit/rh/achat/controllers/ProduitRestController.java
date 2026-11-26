package tn.esprit.rh.achat.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.achat.dto.ProduitDTO;
import tn.esprit.rh.achat.dto.mapper.ProduitMapper;
import tn.esprit.rh.achat.entities.Produit;
import tn.esprit.rh.achat.services.IProduitService;

import java.util.List;
import java.util.stream.Collectors;


@RestController
@Tag(name = "Gestion des produits")
@RequestMapping("/produit")
public class ProduitRestController {

	@Autowired
	IProduitService produitService;

	// http://localhost:8089/SpringMVC/produit/retrieve-all-produits
	@GetMapping("/retrieve-all-produits")
	public List<ProduitDTO> getProduits() {
		return produitService.retrieveAllProduits()
				.stream()
				.map(ProduitMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8089/SpringMVC/produit/retrieve-produit/8
	@GetMapping("/retrieve-produit/{produit-id}")
	public ProduitDTO retrieveProduit(@PathVariable("produit-id") Long produitId) {
		return ProduitMapper.toDTO(produitService.retrieveProduit(produitId));
	}

	// http://localhost:8089/SpringMVC/produit/add-produit
	@PostMapping("/add-produit")
	public ProduitDTO addProduit(@RequestBody ProduitDTO dto) {
		Produit saved = produitService.addProduit(ProduitMapper.toEntity(dto));
		return ProduitMapper.toDTO(saved);
	}

	// http://localhost:8089/SpringMVC/produit/remove-produit/{produit-id}
	@DeleteMapping("/remove-produit/{produit-id}")
	public void removeProduit(@PathVariable("produit-id") Long produitId) {
		produitService.deleteProduit(produitId);
	}

	/*
	 * Loads the existing produit and copies only its scalar fields: the stock and
	 * categorie produit links are kept (the DTO does not carry them).
	 */
	// http://localhost:8089/SpringMVC/produit/modify-produit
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
	// http://localhost:8089/SpringMVC/produit/assignProduitToStock/1/5
	@PutMapping(value = "/assignProduitToStock/{idProduit}/{idStock}")
	public void assignProduitToStock(@PathVariable("idProduit") Long idProduit, @PathVariable("idStock") Long idStock) {
		produitService.assignProduitToStock(idProduit, idStock);
	}

	/*
	 * Revenu Brut d'un produit (qte * prix unitaire de toutes les lignes du
	 * detailFacture du produit envoyé en paramètre )
	 */
	// http://localhost:8089/SpringMVC/produit/getRevenuBrutProduit/1/{startDate}/{endDate}
/*	@GetMapping(value = "/getRevenuBrutProduit/{idProduit}/{startDate}/{endDate}")
	public float getRevenuBrutProduit(@PathVariable("idProduit") Long idProduit,
			@PathVariable(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date startDate,
			@PathVariable(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date endDate) {

		return produitService.getRevenuBrutProduit(idProduit, startDate, endDate);
	}*/

}
