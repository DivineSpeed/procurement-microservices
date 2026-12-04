package tn.esprit.rh.facture.dto.mapper;

import tn.esprit.rh.facture.dto.DetailFactureDTO;
import tn.esprit.rh.facture.dto.FactureDTO;
import tn.esprit.rh.facture.entities.DetailFacture;
import tn.esprit.rh.facture.entities.Facture;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
        dto.setFournisseurId(facture.getFournisseurId());
        dto.setOperateurId(facture.getOperateurId());
        dto.setStatut(facture.getStatut());
        dto.setMotifStatut(facture.getMotifStatut());
        if (facture.getDetailsFacture() != null) {
            List<DetailFactureDTO> lignes = facture.getDetailsFacture().stream()
                    .map(FactureMapper::lineToDTO)
                    // stable order in the JSON (the entity holds a Set); unsaved lines (null id) last
                    .sorted(Comparator.comparing(DetailFactureDTO::getIdDetailFacture,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .collect(Collectors.toList());
            dto.setDetailsFacture(lignes);
        }
        return dto;
    }

    /**
     * Dates, archivee and statut are not copied: the server sets them on create. Line amounts are computed by the
     * server.
     */
    public static Facture toEntity(FactureDTO dto) {
        if (dto == null) return null;
        Facture facture = new Facture();
        facture.setIdFacture(dto.getIdFacture());
        facture.setMontantRemise(dto.getMontantRemise());
        facture.setMontantFacture(dto.getMontantFacture());
        facture.setFournisseurId(dto.getFournisseurId());
        facture.setOperateurId(dto.getOperateurId());
        Set<DetailFacture> lignes = new HashSet<>();
        if (dto.getDetailsFacture() != null) {
            for (DetailFactureDTO l : dto.getDetailsFacture()) {
                DetailFacture d = lineToEntity(l);
                d.setFacture(facture);
                lignes.add(d);
            }
        }
        facture.setDetailsFacture(lignes);
        return facture;
    }

    static DetailFactureDTO lineToDTO(DetailFacture d) {
        DetailFactureDTO dto = new DetailFactureDTO();
        dto.setIdDetailFacture(d.getIdDetailFacture());
        dto.setProduitId(d.getProduitId());
        dto.setQteCommandee(d.getQteCommandee());
        dto.setPourcentageRemise(d.getPourcentageRemise());
        dto.setMontantRemise(d.getMontantRemise());
        dto.setPrixTotalDetail(d.getPrixTotalDetail());
        return dto;
    }

    static DetailFacture lineToEntity(DetailFactureDTO dto) {
        DetailFacture d = new DetailFacture();
        d.setProduitId(dto.getProduitId());
        d.setQteCommandee(dto.getQteCommandee());
        d.setPourcentageRemise(dto.getPourcentageRemise());
        return d;
    }
}
