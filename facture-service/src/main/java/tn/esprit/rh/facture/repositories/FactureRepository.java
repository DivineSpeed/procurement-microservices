package tn.esprit.rh.facture.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.StatutFacture;

import java.util.Date;
import java.util.List;

@Repository
public interface FactureRepository extends JpaRepository<Facture, Long> {

	/** Invoices of a fournisseur (by id: the Fournisseur entity is in fournisseur-service). */
	List<Facture> findByFournisseurId(Long fournisseurId);

	@Query("SELECT f.idFacture FROM Facture f WHERE f.statut = :statut ORDER BY f.idFacture")
	List<Long> findIdsByStatut(@Param("statut") StatutFacture statut);

	/** COALESCE: 0 instead of null when there is no invoice in the period (null could not be unboxed to float). */
	@Query("SELECT COALESCE(sum(f.montantFacture), 0) FROM Facture f where f.dateCreationFacture between :startDate"
			+ " and :endDate and f.archivee=false")
	float getTotalFacturesEntreDeuxDates(@Param("startDate") Date startDate, @Param("endDate") Date endDate);
}
