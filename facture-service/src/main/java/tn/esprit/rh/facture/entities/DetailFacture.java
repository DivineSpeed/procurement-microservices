package tn.esprit.rh.facture.entities;

import java.io.Serializable;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Invoice line. The produit lives in produit-service: only its id is stored (was @ManyToOne Produit);
 * its price is read through Feign when the invoice is created, and the line amounts are computed from it.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class DetailFacture implements Serializable {
	private static final long serialVersionUID = 1L;
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long idDetailFacture;
	private Integer qteCommandee;
	/** Line total after discount: prix x qte - montantRemise. */
	private float prixTotalDetail;
	private Integer pourcentageRemise;
	/** Discount amount of the line: prix x qte x pourcentageRemise / 100. */
	private float montantRemise;
	private Long produitId;
	@ManyToOne
	@JsonIgnore
	private Facture facture;
}
