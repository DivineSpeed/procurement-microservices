package tn.esprit.rh.achat.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.achat.dto.SecteurActiviteDTO;
import tn.esprit.rh.achat.dto.mapper.SecteurActiviteMapper;
import tn.esprit.rh.achat.entities.SecteurActivite;
import tn.esprit.rh.achat.services.ISecteurActiviteService;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Gestion des secteurs activites")
@RequestMapping("/secteurActivite")
public class SecteurActiviteController {

	@Autowired
	ISecteurActiviteService secteurActiviteService;

	// http://localhost:8089/SpringMVC/secteurActivite/retrieve-all-secteurActivite
	@GetMapping("/retrieve-all-secteurActivite")
	public List<SecteurActiviteDTO> getSecteurActivite() {
		return secteurActiviteService.retrieveAllSecteurActivite()
				.stream()
				.map(SecteurActiviteMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8089/SpringMVC/secteurActivite/retrieve-secteurActivite/8
	@GetMapping("/retrieve-secteurActivite/{secteurActivite-id}")
	public SecteurActiviteDTO retrieveSecteurActivite(@PathVariable("secteurActivite-id") Long secteurActiviteId) {
		return SecteurActiviteMapper.toDTO(secteurActiviteService.retrieveSecteurActivite(secteurActiviteId));
	}

	// http://localhost:8089/SpringMVC/secteurActivite/add-secteurActivite
	@PostMapping("/add-secteurActivite")
	public SecteurActiviteDTO addSecteurActivite(@RequestBody SecteurActiviteDTO dto) {
		SecteurActivite saved = secteurActiviteService.addSecteurActivite(SecteurActiviteMapper.toEntity(dto));
		return SecteurActiviteMapper.toDTO(saved);
	}

	// http://localhost:8089/SpringMVC/secteurActivite/remove-secteurActivite/{secteurActivite-id}
	@DeleteMapping("/remove-secteurActivite/{secteurActivite-id}")
	public void removeSecteurActivite(@PathVariable("secteurActivite-id") Long secteurActiviteId) {
		secteurActiviteService.deleteSecteurActivite(secteurActiviteId);
	}

	// Loads the existing secteur and copies only its scalar fields
	// http://localhost:8089/SpringMVC/secteurActivite/modify-secteurActivite
	@PutMapping("/modify-secteurActivite")
	public SecteurActiviteDTO modifySecteurActivite(@RequestBody SecteurActiviteDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdSecteurActivite(), "idSecteurActivite");
		SecteurActivite existing = RestPreconditions.requireFound(
				secteurActiviteService.retrieveSecteurActivite(id), "SecteurActivite", id);
		SecteurActiviteMapper.updateEntity(existing, dto);
		return SecteurActiviteMapper.toDTO(secteurActiviteService.updateSecteurActivite(existing));
	}


}
