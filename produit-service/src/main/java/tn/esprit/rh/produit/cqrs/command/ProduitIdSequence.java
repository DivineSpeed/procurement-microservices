package tn.esprit.rh.produit.cqrs.command;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One row (id 1): the next produit id to hand out. Lives in produit_db, shared by every produit-service instance;
 * read and incremented under a row lock (ProduitIdAllocator), so two instances never hand out the same id.
 */
@Entity
@Table(name = "produit_id_sequence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProduitIdSequence {

	@Id
	private Integer id;
	private Long nextVal;
}
