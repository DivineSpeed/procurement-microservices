package tn.esprit.rh.produit.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.esprit.rh.produit.entities.Produit;

import java.util.Optional;

/** Read model of the produits (CQRS, Phase 7): written only by ProduitProjection, read by its query handlers. */
@Repository
public interface ProduitRepository extends JpaRepository<Produit, Long> {
	// The monolith's commented "revenu brut" query joined DetailFacture: invoice lines now live in
	// facture-service, so such a figure belongs there (it knows the lines and can ask produit-service).

	/** Highest produit id (empty when there is none): where ProduitIdAllocator starts its sequence. */
	@Query("select max(p.idProduit) from Produit p")
	Optional<Long> findMaxId();
}
