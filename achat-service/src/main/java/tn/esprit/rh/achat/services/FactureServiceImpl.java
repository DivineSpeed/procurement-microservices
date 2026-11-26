package tn.esprit.rh.achat.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.achat.entities.*;
import tn.esprit.rh.achat.repositories.*;

import jakarta.transaction.Transactional;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
@Log4j2
@Transactional
public class FactureServiceImpl implements IFactureService {

	@Autowired
	FactureRepository factureRepository;
	@Autowired
	OperateurRepository operateurRepository;
	@Autowired
	DetailFactureRepository detailFactureRepository;
	@Autowired
	FournisseurRepository fournisseurRepository;
	@Autowired
	ProduitRepository produitRepository;
    @Autowired
    ReglementServiceImpl reglementService;

	@Override
	public List<Facture> retrieveAllFactures() {
		log.info("Fetching all factures");
		List<Facture> factures = (List<Facture>) factureRepository.findAll();
		for (Facture facture : factures) {
			log.debug("Facture id={}, montant={}, archivee={}",
					facture.getIdFacture(), facture.getMontantFacture(), facture.getArchivee());
		}
		log.info("Retrieved {} facture(s)", factures.size());
		return factures;
	}


	public Facture addFacture(Facture f) {
		log.info("Adding facture: montant={}", f.getMontantFacture());
		Facture saved = factureRepository.save(f);
		log.info("Facture added with id={}", saved == null ? null : saved.getIdFacture());
		return saved;
	}



	@Override
	public void cancelFacture(Long factureId) {
		log.info("Cancelling facture id={}", factureId);
		// Méthode 01
		//Facture facture = factureRepository.findById(factureId).get();
		Facture facture = factureRepository.findById(factureId).orElse(new Facture());
		if (facture.getIdFacture() == null) {
			log.warn("No facture found with id={}, nothing to archive", factureId);
		}
		facture.setArchivee(true);
		factureRepository.save(facture);
		//Méthode 02 (Avec JPQL)
		factureRepository.updateFacture(factureId);
		log.info("Facture id={} archived", factureId);
	}

	@Override
	public Facture retrieveFacture(Long factureId) {
		log.info("Fetching facture id={}", factureId);
		Facture facture = factureRepository.findById(factureId).orElse(null);
		if (facture == null) {
			log.warn("No facture found with id={}", factureId);
		} else {
			log.debug("Found facture: montant={}, archivee={}", facture.getMontantFacture(), facture.getArchivee());
		}
		return facture;
	}

	@Override
	public List<Facture> getFacturesByFournisseur(Long idFournisseur) {
		log.info("Fetching factures of fournisseur id={}", idFournisseur);
		Fournisseur fournisseur = fournisseurRepository.findById(idFournisseur).orElse(null);
		if (fournisseur == null) {
			log.error("Cannot list factures: fournisseur id={} not found", idFournisseur);
		}
		return new java.util.ArrayList<>(fournisseur.getFactures());
	}

	@Override
	public void assignOperateurToFacture(Long idOperateur, Long idFacture) {
		log.info("Assigning operateur id={} to facture id={}", idOperateur, idFacture);
		Facture facture = factureRepository.findById(idFacture).orElse(null);
		Operateur operateur = operateurRepository.findById(idOperateur).orElse(null);
		if (facture == null) {
			log.warn("Facture id={} not found", idFacture);
		}
		if (operateur == null) {
			log.error("Cannot assign: operateur id={} not found", idOperateur);
		}
		operateur.getFactures().add(facture);
		operateurRepository.save(operateur);
		log.info("Operateur id={} assigned to facture id={}", idOperateur, idFacture);
	}

	@Override
	public float pourcentageRecouvrement(Date startDate, Date endDate) {
		log.info("Computing pourcentage de recouvrement between {} and {}", startDate, endDate);
		float totalFacturesEntreDeuxDates = factureRepository.getTotalFacturesEntreDeuxDates(startDate,endDate);
		float totalRecouvrementEntreDeuxDates =reglementService.getChiffreAffaireEntreDeuxDate(startDate,endDate);
		log.debug("Total factures={}, total recouvrement={}", totalFacturesEntreDeuxDates, totalRecouvrementEntreDeuxDates);
		if (totalFacturesEntreDeuxDates == 0) {
			log.warn("No factures between {} and {}: percentage is undefined", startDate, endDate);
		}
		float pourcentage=(totalRecouvrementEntreDeuxDates/totalFacturesEntreDeuxDates)*100;
		log.info("Pourcentage de recouvrement={}", pourcentage);
		return pourcentage;
	}


}
