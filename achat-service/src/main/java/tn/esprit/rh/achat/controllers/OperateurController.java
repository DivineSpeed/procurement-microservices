package tn.esprit.rh.achat.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.achat.dto.OperateurDTO;
import tn.esprit.rh.achat.dto.OperateurRequestDTO;
import tn.esprit.rh.achat.dto.mapper.OperateurMapper;
import tn.esprit.rh.achat.entities.Operateur;
import tn.esprit.rh.achat.services.IOperateurService;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Gestion des opérateurs")
@RequestMapping("/operateur")
public class OperateurController {

	@Autowired
	IOperateurService operateurService;

	// http://localhost:8089/SpringMVC/operateur/retrieve-all-operateurs
	@GetMapping("/retrieve-all-operateurs")
	public List<OperateurDTO> getOperateurs() {
		return operateurService.retrieveAllOperateurs()
				.stream()
				.map(OperateurMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8089/SpringMVC/operateur/retrieve-operateur/8
	@GetMapping("/retrieve-operateur/{operateur-id}")
	public OperateurDTO retrieveOperateur(@PathVariable("operateur-id") Long operateurId) {
		return OperateurMapper.toDTO(operateurService.retrieveOperateur(operateurId));
	}

	// http://localhost:8089/SpringMVC/operateur/add-operateur
	@PostMapping("/add-operateur")
	public OperateurDTO addOperateur(@RequestBody OperateurRequestDTO dto) {
		Operateur saved = operateurService.addOperateur(OperateurMapper.toEntity(dto));
		return OperateurMapper.toDTO(saved);
	}

	// http://localhost:8089/SpringMVC/operateur/remove-operateur/{operateur-id}
	@DeleteMapping("/remove-operateur/{operateur-id}")
	public void removeOperateur(@PathVariable("operateur-id") Long operateurId) {
		operateurService.deleteOperateur(operateurId);
	}

	/*
	 * Loads the existing operateur and copies only its scalar fields: the factures
	 * (join table) are kept, and the password changes only if one is provided.
	 */
	// http://localhost:8089/SpringMVC/operateur/modify-operateur
	@PutMapping("/modify-operateur")
	public OperateurDTO modifyOperateur(@RequestBody OperateurRequestDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdOperateur(), "idOperateur");
		Operateur existing = RestPreconditions.requireFound(operateurService.retrieveOperateur(id), "Operateur", id);
		OperateurMapper.updateEntity(existing, dto);
		return OperateurMapper.toDTO(operateurService.updateOperateur(existing));
	}


}
