package tn.esprit.rh.produit.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.rh.produit.entities.Produit;

@Repository
public interface ProduitRepository extends JpaRepository<Produit, Long> {
	// The monolith's commented "revenu brut" query joined DetailFacture: invoice lines now live in
	// facture-service, so such a figure belongs there (it knows the lines and can ask produit-service).
}
