package tn.esprit.rh.facture.clients.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What facture-service reads from operateur-service's OperateurDTO (which never contains the password). */
@Getter
@Setter
@NoArgsConstructor
public class OperateurDTO {
	private Long idOperateur;
	private String nom;
	private String prenom;
}
