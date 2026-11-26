package tn.esprit.rh.fournisseur.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.fournisseur.dto.FournisseurDTO;
import tn.esprit.rh.fournisseur.dto.mapper.FournisseurMapper;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.services.IFournisseurService;

import java.util.List;
import java.util.stream.Collectors;


@RestController
@Tag(name = "Gestion des fournisseurs")
@RequestMapping("/fournisseur")
public class FournisseurRestController {

	@Autowired
	IFournisseurService fournisseurService;

	// http://localhost:8092/fournisseur/retrieve-all-fournisseurs
	@GetMapping("/retrieve-all-fournisseurs")
	public List<FournisseurDTO> getFournisseurs() {
		return fournisseurService.retrieveAllFournisseurs()
				.stream()
				.map(FournisseurMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8092/fournisseur/retrieve-fournisseur/8
	// 404 when it does not exist (the monolith answered 200 with an empty body): facture-service relies on it
	// through Feign to know whether a fournisseur exists.
	@GetMapping("/retrieve-fournisseur/{fournisseur-id}")
	public FournisseurDTO retrieveFournisseur(@PathVariable("fournisseur-id") Long fournisseurId) {
		return FournisseurMapper.toDTO(RestPreconditions.requireFound(
				fournisseurService.retrieveFournisseur(fournisseurId), "Fournisseur", fournisseurId));
	}

	/*
	 * The service always creates a fresh DetailFournisseur (with the collaboration date),
	 * so the email/adresse/matricule sent in the request are applied to it afterwards.
	 */
	// http://localhost:8092/fournisseur/add-fournisseur
	@PostMapping("/add-fournisseur")
	public FournisseurDTO addFournisseur(@RequestBody FournisseurDTO dto) {
		Fournisseur saved = fournisseurService.addFournisseur(FournisseurMapper.toEntity(dto));
		if (FournisseurMapper.hasDetail(dto)) {
			FournisseurMapper.applyDetail(saved, dto);
			saved = fournisseurService.updateFournisseur(saved);
		}
		return FournisseurMapper.toDTO(saved);
	}

	// http://localhost:8092/fournisseur/remove-fournisseur/{fournisseur-id}
	@DeleteMapping("/remove-fournisseur/{fournisseur-id}")
	public void removeFournisseur(@PathVariable("fournisseur-id") Long fournisseurId) {
		fournisseurService.deleteFournisseur(fournisseurId);
	}

	/*
	 * Loads the existing fournisseur and copies only its scalar fields: secteurs d'activite
	 * are kept, and the existing DetailFournisseur is updated in place (same id).
	 */
	// http://localhost:8092/fournisseur/modify-fournisseur
	@PutMapping("/modify-fournisseur")
	public FournisseurDTO modifyFournisseur(@RequestBody FournisseurDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdFournisseur(), "idFournisseur");
		Fournisseur existing = RestPreconditions.requireFound(fournisseurService.retrieveFournisseur(id), "Fournisseur", id);
		FournisseurMapper.updateEntity(existing, dto);
		return FournisseurMapper.toDTO(fournisseurService.updateFournisseur(existing));
	}

	// http://localhost:8092/fournisseur/assignSecteurActiviteToFournisseur/1/5
	@PutMapping(value = "/assignSecteurActiviteToFournisseur/{idSecteurActivite}/{idFournisseur}")
	public void assignSecteurActiviteToFournisseur(@PathVariable("idSecteurActivite") Long idSecteurActivite,
												   @PathVariable("idFournisseur") Long idFournisseur) {
		fournisseurService.assignSecteurActiviteToFournisseur(idSecteurActivite, idFournisseur);
	}

}
