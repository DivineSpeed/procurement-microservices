package tn.esprit.rh.facture.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Invoice line. Sent: produitId, qteCommandee, pourcentageRemise. Computed by the server: the two amounts. */
@Getter
@Setter
@NoArgsConstructor
public class DetailFactureDTO {
    private Long idDetailFacture;
    private Long produitId;
    private Integer qteCommandee;
    private Integer pourcentageRemise;
    private float montantRemise;
    private float prixTotalDetail;
}
