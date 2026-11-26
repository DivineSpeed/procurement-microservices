package tn.esprit.rh.achat.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.achat.entities.Reglement;
import tn.esprit.rh.achat.repositories.FactureRepository;
import tn.esprit.rh.achat.repositories.ReglementRepository;

import java.util.Date;
import java.util.List;

@Service
@Log4j2
public class ReglementServiceImpl implements IReglementService {

	@Autowired
	FactureRepository factureRepository;
	@Autowired
	ReglementRepository reglementRepository;

	@Override
	public List<Reglement> retrieveAllReglements() {
		log.info("Fetching all reglements");
		List<Reglement> reglements = (List<Reglement>) reglementRepository.findAll();
		for (Reglement reglement : reglements) {
			log.debug("Reglement id={}, montantPaye={}, payee={}",
					reglement.getIdReglement(), reglement.getMontantPaye(), reglement.getPayee());
		}
		log.info("Retrieved {} reglement(s)", reglements.size());
		return reglements;
	}

	@Override
	public Reglement addReglement(Reglement r) {
		log.info("Adding reglement for facture id={}", r.getFacture() == null ? null : r.getFacture().getIdFacture());
		log.debug("Reglement to save: montantPaye={}, montantRestant={}, payee={}",
				r.getMontantPaye(), r.getMontantRestant(), r.getPayee());
		reglementRepository.save(r);
		log.info("Reglement added with id={}", r.getIdReglement());
		return r;
	}

	@Override
	public Reglement retrieveReglement(Long id) {
		log.info("Fetching reglement id={}", id);
		Reglement reglement = reglementRepository.findById(id).orElse(null);
		if (reglement == null) {
			log.warn("No reglement found with id={}", id);
		} else {
			log.debug("Found reglement: montantPaye={}, payee={}", reglement.getMontantPaye(), reglement.getPayee());
		}
		return reglement;
	}

	@Override
	public List<Reglement> retrieveReglementByFacture(Long idFacture) {
		log.info("Fetching reglements of facture id={}", idFacture);
		List<Reglement> reglements = reglementRepository.retrieveReglementByFacture(idFacture);
		log.info("Found {} reglement(s) for facture id={}", reglements.size(), idFacture);
		return reglements;

		// ou bien(Sans JPQL)
		// Facture f= factureRepository.findById(idFacture).get();
		// return (List<Reglement>) f.getReglements();
	}

	@Override
	public float getChiffreAffaireEntreDeuxDate(Date startDate, Date endDate) {
		log.info("Computing chiffre d'affaire between {} and {}", startDate, endDate);
		float chiffreAffaire = reglementRepository.getChiffreAffaireEntreDeuxDate(startDate, endDate);
		log.info("Chiffre d'affaire={}", chiffreAffaire);
		return chiffreAffaire;
	}

}
