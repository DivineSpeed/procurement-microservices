package tn.esprit.rh.facture.services;

import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.StatutFacture;

import java.util.Date;
import java.util.List;

public interface IFactureService {
	List<Facture> retrieveAllFactures();

	FacturesDuFournisseur getFacturesByFournisseur(Long idFournisseur);

	Facture addFacture(Facture f);

	void cancelFacture(Long id);

	Facture retrieveFacture(Long id);

	void assignOperateurToFacture(Long idOperateur, Long idFacture);

	float pourcentageRecouvrement(Date startDate, Date endDate);

	/** Ids of the invoices accepted EN_ATTENTE, oldest first (for FactureRevalidationJob). */
	List<Long> idsFacturesEnAttente();

	/** Completes one pending invoice (VALIDEE or REJETEE); throws DependencyUnavailableException if still impossible. */
	StatutFacture revaliderFacture(Long idFacture);
}
