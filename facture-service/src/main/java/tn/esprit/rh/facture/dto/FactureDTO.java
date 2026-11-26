package tn.esprit.rh.facture.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Same fields as the monolith's FactureDTO (the Angular front keeps working) + the references by id and the lines.
 * On create: dates, archivee and (when lines are sent) both amounts are set by the server.
 */
@Getter
@Setter
@NoArgsConstructor
public class FactureDTO {
    private Long idFacture;
    private float montantRemise;
    private float montantFacture;
    private Date dateCreationFacture;
    private Date dateDerniereModificationFacture;
    private Boolean archivee;
    private Long fournisseurId;
    private Long operateurId;
    private List<DetailFactureDTO> detailsFacture = new ArrayList<>();
}
