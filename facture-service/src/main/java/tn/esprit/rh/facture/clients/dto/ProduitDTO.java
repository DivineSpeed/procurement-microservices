package tn.esprit.rh.facture.clients.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * What facture-service reads from produit-service's ProduitDTO (each service owns its DTOs, no shared library).
 * Other JSON fields (dates...) are ignored: Spring Boot's ObjectMapper does not fail on unknown properties.
 */
@Getter
@Setter
@NoArgsConstructor
public class ProduitDTO {
	private Long idProduit;
	private String codeProduit;
	private String libelleProduit;
	private float prix;
}
