package tn.esprit.rh.achat.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.achat.dto.ReglementDTO;
import tn.esprit.rh.achat.dto.mapper.ReglementMapper;
import tn.esprit.rh.achat.entities.Reglement;
import tn.esprit.rh.achat.services.IReglementService;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Gestion des reglements")
@RequestMapping("/reglement")
public class ReglementRestController {

    @Autowired
    IReglementService reglementService;


    // http://localhost:8089/SpringMVC/reglement/add-reglement
    @PostMapping("/add-reglement")
    public ReglementDTO addReglement(@RequestBody ReglementDTO dto) {
        Reglement saved = reglementService.addReglement(ReglementMapper.toEntity(dto));
        return ReglementMapper.toDTO(saved);
    }

    // http://localhost:8089/SpringMVC/reglement/retrieve-all-reglements
    @GetMapping("/retrieve-all-reglements")
    public List<ReglementDTO> getReglement() {
        return reglementService.retrieveAllReglements()
                .stream()
                .map(ReglementMapper::toDTO)
                .collect(Collectors.toList());
    }

    // http://localhost:8089/SpringMVC/reglement/retrieve-reglement/8
    @GetMapping("/retrieve-reglement/{reglement-id}")
    public ReglementDTO retrieveReglement(@PathVariable("reglement-id") Long reglementId) {
        return ReglementMapper.toDTO(reglementService.retrieveReglement(reglementId));
    }

    // http://localhost:8089/SpringMVC/reglement/retrieveReglementByFacture/8
    @GetMapping("/retrieveReglementByFacture/{facture-id}")
    public List<ReglementDTO> retrieveReglementByFacture(@PathVariable("facture-id") Long factureId) {
        return reglementService.retrieveReglementByFacture(factureId)
                .stream()
                .map(ReglementMapper::toDTO)
                .collect(Collectors.toList());
    }

    // http://localhost:8089/SpringMVC/reglement/getChiffreAffaireEntreDeuxDate/{startDate}/{endDate}
    @GetMapping(value = "/getChiffreAffaireEntreDeuxDate/{startDate}/{endDate}")
    public float getChiffreAffaireEntreDeuxDate(
            @PathVariable(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date startDate,
            @PathVariable(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date endDate) {
        try {
            return reglementService.getChiffreAffaireEntreDeuxDate(startDate, endDate);
        } catch (Exception e) {
            return 0;
        }
    }
}
