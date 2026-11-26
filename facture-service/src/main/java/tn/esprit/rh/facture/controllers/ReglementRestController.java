package tn.esprit.rh.facture.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.facture.dto.ReglementDTO;
import tn.esprit.rh.facture.dto.mapper.ReglementMapper;
import tn.esprit.rh.facture.entities.Reglement;
import tn.esprit.rh.facture.services.IReglementService;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Gestion des reglements")
@RequestMapping("/reglement")
public class ReglementRestController {

    @Autowired
    IReglementService reglementService;


    // http://localhost:8094/reglement/add-reglement   (404 when factureId does not exist)
    @PostMapping("/add-reglement")
    public ReglementDTO addReglement(@RequestBody ReglementDTO dto) {
        Reglement saved = reglementService.addReglement(ReglementMapper.toEntity(dto));
        return ReglementMapper.toDTO(saved);
    }

    // http://localhost:8094/reglement/retrieve-all-reglements
    @GetMapping("/retrieve-all-reglements")
    public List<ReglementDTO> getReglement() {
        return reglementService.retrieveAllReglements()
                .stream()
                .map(ReglementMapper::toDTO)
                .collect(Collectors.toList());
    }

    // http://localhost:8094/reglement/retrieve-reglement/8   (404 when it does not exist)
    @GetMapping("/retrieve-reglement/{reglement-id}")
    public ReglementDTO retrieveReglement(@PathVariable("reglement-id") Long reglementId) {
        return ReglementMapper.toDTO(RestPreconditions.requireFound(
                reglementService.retrieveReglement(reglementId), "Reglement", reglementId));
    }

    // http://localhost:8094/reglement/retrieveReglementByFacture/8
    @GetMapping("/retrieveReglementByFacture/{facture-id}")
    public List<ReglementDTO> retrieveReglementByFacture(@PathVariable("facture-id") Long factureId) {
        return reglementService.retrieveReglementByFacture(factureId)
                .stream()
                .map(ReglementMapper::toDTO)
                .collect(Collectors.toList());
    }

    // http://localhost:8094/reglement/getChiffreAffaireEntreDeuxDate/{startDate}/{endDate}
    // (the query already returns 0 for an empty period; no catch-all hiding database errors)
    @GetMapping(value = "/getChiffreAffaireEntreDeuxDate/{startDate}/{endDate}")
    public float getChiffreAffaireEntreDeuxDate(
            @PathVariable(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date startDate,
            @PathVariable(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date endDate) {
        return reglementService.getChiffreAffaireEntreDeuxDate(startDate, endDate);
    }
}
