package tn.esprit.rh.produit.cqrs.command;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProduitIdSequenceRepository extends JpaRepository<ProduitIdSequence, Integer> {

	/** SELECT ... FOR UPDATE: the other instance waits until this transaction has taken its id. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from ProduitIdSequence s where s.id = :id")
	Optional<ProduitIdSequence> lockById(@Param("id") Integer id);
}
