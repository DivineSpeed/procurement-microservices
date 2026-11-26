package tn.esprit.rh.facture.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.facture.dto.FactureDTO;
import tn.esprit.rh.facture.dto.mapper.FactureMapper;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.services.IFactureService;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;


@RestController
@Tag(name = "Gestion des factures")
@RequestMapping("/facture")
public class FactureRestController {

    @Autowired
    IFactureService factureService;

    // http://localhost:8094/facture/retrieve-all-factures
    @GetMapping("/retrieve-all-factures")
    public List<FactureDTO> getFactures() {
        return factureService.retrieveAllFactures()
                .stream()
                .map(FactureMapper::toDTO)
                .collect(Collectors.toList());
    }

    // http://localhost:8094/facture/retrieve-facture/8   (404 when it does not exist)
    @GetMapping("/retrieve-facture/{facture-id}")
    public FactureDTO retrieveFacture(@PathVariable("facture-id") Long factureId) {
        return FactureMapper.toDTO(RestPreconditions.requireFound(
                factureService.retrieveFacture(factureId), "Facture", factureId));
    }

    /*
     * fournisseurId (optional) is checked in fournisseur-service; each line (optional) is priced from
     * produit-service. Unknown reference -> 404, invalid line -> 400.
     */
    // http://localhost:8094/facture/add-facture
    @PostMapping("/add-facture")
    public FactureDTO addFacture(@RequestBody FactureDTO dto) {
        Facture saved = factureService.addFacture(FactureMapper.toEntity(dto));
        return FactureMapper.toDTO(saved);
    }

    /*
     * une facture peut etre annulé si elle a été saisie par erreur Pour ce
     * faire, il suffit de mettre le champs active à false
     */
    // http://localhost:8094/facture/cancel-facture/{facture-id}   (404 when it does not exist)
    @PutMapping("/cancel-facture/{facture-id}")
    public void cancelFacture(@PathVariable("facture-id") Long factureId) {
        factureService.cancelFacture(factureId);
    }

    // http://localhost:8094/facture/getFactureByFournisseur/{fournisseur-id}   (404 when fournisseur-service does not know it)
    @GetMapping("/getFactureByFournisseur/{fournisseur-id}")
    public List<FactureDTO> getFactureByFournisseur(@PathVariable("fournisseur-id") Long fournisseurId) {
        return factureService.getFacturesByFournisseur(fournisseurId)
                .stream()
                .map(FactureMapper::toDTO)
                .collect(Collectors.toList());
    }

    // http://localhost:8094/facture/assignOperateurToFacture/1/1   (404 when the facture or the operateur does not exist)
    @PutMapping(value = "/assignOperateurToFacture/{idOperateur}/{idFacture}")
    public void assignOperateurToFacture(@PathVariable("idOperateur") Long idOperateur, @PathVariable("idFacture") Long idFacture) {
        factureService.assignOperateurToFacture(idOperateur, idFacture);
    }

    // http://localhost:8094/facture/pourcentageRecouvrement/{startDate}/{endDate}
    // (0 when there is no invoice in the period; the monolith's catch-all that also hid database errors is gone)
    @GetMapping(value = "/pourcentageRecouvrement/{startDate}/{endDate}")
    public float pourcentageRecouvrement(
            @PathVariable(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date startDate,
            @PathVariable(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date endDate) {
        return factureService.pourcentageRecouvrement(startDate, endDate);
    }

}
