package tn.esprit.rh.facture.clients.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What facture-service reads from fournisseur-service's FournisseurDTO (other fields ignored). */
@Getter
@Setter
@NoArgsConstructor
public class FournisseurDTO {
	private Long idFournisseur;
	private String code;
	private String libelle;
}
