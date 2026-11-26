package tn.esprit.rh.operateur.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.operateur.dto.OperateurDTO;
import tn.esprit.rh.operateur.dto.OperateurRequestDTO;
import tn.esprit.rh.operateur.dto.mapper.OperateurMapper;
import tn.esprit.rh.operateur.entities.Operateur;
import tn.esprit.rh.operateur.services.IOperateurService;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Gestion des opérateurs")
@RequestMapping("/operateur")
public class OperateurController {

	@Autowired
	IOperateurService operateurService;

	// http://localhost:8093/operateur/retrieve-all-operateurs
	@GetMapping("/retrieve-all-operateurs")
	public List<OperateurDTO> getOperateurs() {
		return operateurService.retrieveAllOperateurs()
				.stream()
				.map(OperateurMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8093/operateur/retrieve-operateur/8
	// 404 when it does not exist (the monolith answered 200 with an empty body): facture-service relies on it
	// through Feign before assigning an operateur to a facture.
	@GetMapping("/retrieve-operateur/{operateur-id}")
	public OperateurDTO retrieveOperateur(@PathVariable("operateur-id") Long operateurId) {
		return OperateurMapper.toDTO(RestPreconditions.requireFound(
				operateurService.retrieveOperateur(operateurId), "Operateur", operateurId));
	}

	// http://localhost:8093/operateur/add-operateur
	@PostMapping("/add-operateur")
	public OperateurDTO addOperateur(@RequestBody OperateurRequestDTO dto) {
		Operateur saved = operateurService.addOperateur(OperateurMapper.toEntity(dto));
		return OperateurMapper.toDTO(saved);
	}

	// http://localhost:8093/operateur/remove-operateur/{operateur-id}
	@DeleteMapping("/remove-operateur/{operateur-id}")
	public void removeOperateur(@PathVariable("operateur-id") Long operateurId) {
		operateurService.deleteOperateur(operateurId);
	}

	/*
	 * Loads the existing operateur and copies only its scalar fields; the password
	 * changes (re-hashed) only if one is provided.
	 */
	// http://localhost:8093/operateur/modify-operateur
	@PutMapping("/modify-operateur")
	public OperateurDTO modifyOperateur(@RequestBody OperateurRequestDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdOperateur(), "idOperateur");
		Operateur existing = RestPreconditions.requireFound(operateurService.retrieveOperateur(id), "Operateur", id);
		OperateurMapper.updateEntity(existing, dto);
		return OperateurMapper.toDTO(operateurService.updateOperateur(existing));
	}


}
