package tn.esprit.rh.operateur.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.operateur.entities.Operateur;
import tn.esprit.rh.operateur.repositories.OperateurRepository;

import java.util.List;

@Service
@Log4j2
public class OperateurServiceImpl implements IOperateurService {

	@Autowired
	OperateurRepository operateurRepository;
	@Override
	public List<Operateur> retrieveAllOperateurs() {
		log.info("Fetching all operateurs");
		List<Operateur> operateurs = (List<Operateur>) operateurRepository.findAll();
		for (Operateur operateur : operateurs) {
			log.debug("Operateur id={}, nom={}, prenom={}",
					operateur.getIdOperateur(), operateur.getNom(), operateur.getPrenom());
		}
		log.info("Retrieved {} operateur(s)", operateurs.size());
		return operateurs;
	}

	@Override
	public Operateur addOperateur(Operateur o) {
		// The password is never logged
		log.info("Adding operateur: {} {}", o.getPrenom(), o.getNom());
		operateurRepository.save(o);
		log.info("Operateur added with id={}", o.getIdOperateur());
		return o;
	}

	@Override
	public void deleteOperateur(Long id) {
		log.info("Deleting operateur id={}", id);
		operateurRepository.deleteById(id);
		log.info("Operateur id={} deleted", id);
	}

	@Override
	public Operateur updateOperateur(Operateur o) {
		log.info("Updating operateur id={}", o.getIdOperateur());
		log.debug("New values: nom={}, prenom={}", o.getNom(), o.getPrenom());
		operateurRepository.save(o);
		log.info("Operateur id={} updated", o.getIdOperateur());
		return o;
	}

	@Override
	public Operateur retrieveOperateur(Long id) {
		log.info("Fetching operateur id={}", id);
		Operateur operateur = operateurRepository.findById(id).orElse(null);
		if (operateur == null) {
			log.warn("No operateur found with id={}", id);
		} else {
			log.debug("Found operateur: {} {}", operateur.getPrenom(), operateur.getNom());
		}
		return operateur;
	}

}
