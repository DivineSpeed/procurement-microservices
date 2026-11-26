package tn.esprit.rh.achat.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.achat.dto.CategorieProduitDTO;
import tn.esprit.rh.achat.dto.mapper.CategorieProduitMapper;
import tn.esprit.rh.achat.entities.CategorieProduit;
import tn.esprit.rh.achat.services.ICategorieProduitService;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Gestion des categories Produit")
@RequestMapping("/categorieProduit")
public class CategorieProduitController {

	@Autowired
	ICategorieProduitService categorieProduitService;

	// http://localhost:8089/SpringMVC/categorieProduit/retrieve-all-categorieProduit
	@GetMapping("/retrieve-all-categorieProduit")
	public List<CategorieProduitDTO> getCategorieProduit() {
		return categorieProduitService.retrieveAllCategorieProduits()
				.stream()
				.map(CategorieProduitMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8089/SpringMVC/categorieProduit/retrieve-categorieProduit/8
	@GetMapping("/retrieve-categorieProduit/{categorieProduit-id}")
	public CategorieProduitDTO retrieveCategorieProduit(@PathVariable("categorieProduit-id") Long categorieProduitId) {
		return CategorieProduitMapper.toDTO(categorieProduitService.retrieveCategorieProduit(categorieProduitId));
	}

	// http://localhost:8089/SpringMVC/categorieProduit/add-categorieProduit
	@PostMapping("/add-categorieProduit")
	public CategorieProduitDTO addCategorieProduit(@RequestBody CategorieProduitDTO dto) {
		CategorieProduit saved = categorieProduitService.addCategorieProduit(CategorieProduitMapper.toEntity(dto));
		return CategorieProduitMapper.toDTO(saved);
	}

	// http://localhost:8089/SpringMVC/categorieProduit/remove-categorieProduit/{categorieProduit-id}
	@DeleteMapping("/remove-categorieProduit/{categorieProduit-id}")
	public void removeCategorieProduit(@PathVariable("categorieProduit-id") Long categorieProduitId) {
		categorieProduitService.deleteCategorieProduit(categorieProduitId);
	}

	// Loads the existing categorie and copies only its scalar fields
	// http://localhost:8089/SpringMVC/categorieProduit/modify-categorieProduit
	@PutMapping("/modify-categorieProduit")
	public CategorieProduitDTO modifyCategorieProduit(@RequestBody CategorieProduitDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdCategorieProduit(), "idCategorieProduit");
		CategorieProduit existing = RestPreconditions.requireFound(
				categorieProduitService.retrieveCategorieProduit(id), "CategorieProduit", id);
		CategorieProduitMapper.updateEntity(existing, dto);
		return CategorieProduitMapper.toDTO(categorieProduitService.updateCategorieProduit(existing));
	}


}
