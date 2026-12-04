package tn.esprit.rh.facture.entities;

import java.io.Serializable;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Invoice. In the monolith it had JPA relations to Fournisseur and (through a join table) to Operateur; those
 * entities now live in other services and other databases, so only their ids are stored here.
 * No @AllArgsConstructor on purpose: positional constructors break silently when a field is added or removed.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Facture implements Serializable {
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long idFacture;
	private float montantRemise;
	private float montantFacture;
	@Temporal(TemporalType.DATE)
	private Date dateCreationFacture;
	@Temporal(TemporalType.DATE)
	private Date dateDerniereModificationFacture;
	private Boolean archivee;
	/** fournisseur-service's Fournisseur id (was @ManyToOne Fournisseur), checked through Feign. */
	private Long fournisseurId;
	/** operateur-service's Operateur id (was Operateur.factures + join table), checked through Feign. */
	private Long operateurId;
	/**
	 * VALIDEE / EN_ATTENTE / REJETEE (see StatutFacture). Stored as text. Rows created before #35 have no value:
	 * getStatut() reports them as VALIDEE (they were all checked and priced synchronously).
	 */
	@Enumerated(EnumType.STRING)
	private StatutFacture statut;
	/** Why the invoice is EN_ATTENTE or REJETEE (null when VALIDEE). */
	private String motifStatut;
	/** Invoice lines, saved with the invoice. */
	@OneToMany(mappedBy = "facture", cascade = CascadeType.ALL)
	private Set<DetailFacture> detailsFacture = new HashSet<>();
	@OneToMany(mappedBy = "facture")
	@JsonIgnore
	private Set<Reglement> reglements;

	public StatutFacture getStatut() {
		return statut == null ? StatutFacture.VALIDEE : statut;
	}
}
