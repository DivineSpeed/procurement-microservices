package tn.esprit.rh.facture.dto.mapper;

import tn.esprit.rh.facture.dto.ReglementDTO;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.Reglement;

public class ReglementMapper {

    private ReglementMapper() {}

    public static ReglementDTO toDTO(Reglement reglement) {
        if (reglement == null) return null;
        ReglementDTO dto = new ReglementDTO();
        dto.setIdReglement(reglement.getIdReglement());
        dto.setMontantPaye(reglement.getMontantPaye());
        dto.setMontantRestant(reglement.getMontantRestant());
        dto.setPayee(reglement.getPayee());
        dto.setDateReglement(reglement.getDateReglement());
        if (reglement.getFacture() != null) {
            dto.setFactureId(reglement.getFacture().getIdFacture());
        }
        return dto;
    }

    public static Reglement toEntity(ReglementDTO dto) {
        if (dto == null) return null;
        Reglement reglement = new Reglement();
        reglement.setIdReglement(dto.getIdReglement());
        reglement.setMontantPaye(dto.getMontantPaye());
        reglement.setMontantRestant(dto.getMontantRestant());
        reglement.setPayee(dto.getPayee());
        reglement.setDateReglement(dto.getDateReglement());
        if (dto.getFactureId() != null) {
            // Reference by id only: JPA stores the foreign key without loading the Facture
            Facture facture = new Facture();
            facture.setIdFacture(dto.getFactureId());
            reglement.setFacture(facture);
        }
        return reglement;
    }
}
