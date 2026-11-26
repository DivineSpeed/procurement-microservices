package tn.esprit.rh.achat.dto.mapper;

import tn.esprit.rh.achat.dto.FactureDTO;
import tn.esprit.rh.achat.entities.Facture;

public class FactureMapper {

    private FactureMapper() {}

    public static FactureDTO toDTO(Facture facture) {
        if (facture == null) return null;
        FactureDTO dto = new FactureDTO();
        dto.setIdFacture(facture.getIdFacture());
        dto.setMontantRemise(facture.getMontantRemise());
        dto.setMontantFacture(facture.getMontantFacture());
        dto.setDateCreationFacture(facture.getDateCreationFacture());
        dto.setDateDerniereModificationFacture(facture.getDateDerniereModificationFacture());
        dto.setArchivee(facture.getArchivee());
        return dto;
    }

    public static Facture toEntity(FactureDTO dto) {
        if (dto == null) return null;
        Facture facture = new Facture();
        facture.setIdFacture(dto.getIdFacture());
        facture.setMontantRemise(dto.getMontantRemise());
        facture.setMontantFacture(dto.getMontantFacture());
        facture.setDateCreationFacture(dto.getDateCreationFacture());
        facture.setDateDerniereModificationFacture(dto.getDateDerniereModificationFacture());
        facture.setArchivee(dto.getArchivee());
        return facture;
    }
}
