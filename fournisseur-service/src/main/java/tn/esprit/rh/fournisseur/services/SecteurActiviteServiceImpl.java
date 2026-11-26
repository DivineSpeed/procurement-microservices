package tn.esprit.rh.fournisseur.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;
import tn.esprit.rh.fournisseur.repositories.SecteurActiviteRepository;

import java.util.List;

@Service
@Log4j2
public class SecteurActiviteServiceImpl implements ISecteurActiviteService{

	@Autowired
	SecteurActiviteRepository secteurActiviteRepository;
	@Override
	public List<SecteurActivite> retrieveAllSecteurActivite() {
		log.info("Fetching all secteurs d'activite");
		List<SecteurActivite> secteurs = (List<SecteurActivite>) secteurActiviteRepository.findAll();
		for (SecteurActivite secteur : secteurs) {
			log.debug("SecteurActivite id={}, code={}, libelle={}",
					secteur.getIdSecteurActivite(), secteur.getCodeSecteurActivite(), secteur.getLibelleSecteurActivite());
		}
		log.info("Retrieved {} secteur(s) d'activite", secteurs.size());
		return secteurs;
	}

	@Override
	public SecteurActivite addSecteurActivite(SecteurActivite sa) {
		log.info("Adding secteur activite: code={}", sa.getCodeSecteurActivite());
		secteurActiviteRepository.save(sa);
		log.info("SecteurActivite added with id={}", sa.getIdSecteurActivite());
		return sa;
	}

	@Override
	public void deleteSecteurActivite(Long id) {
		log.info("Deleting secteur activite id={}", id);
		secteurActiviteRepository.deleteById(id);
		log.info("SecteurActivite id={} deleted", id);
	}

	@Override
	public SecteurActivite updateSecteurActivite(SecteurActivite sa) {
		log.info("Updating secteur activite id={}", sa.getIdSecteurActivite());
		log.debug("New values: code={}, libelle={}", sa.getCodeSecteurActivite(), sa.getLibelleSecteurActivite());
		secteurActiviteRepository.save(sa);
		log.info("SecteurActivite id={} updated", sa.getIdSecteurActivite());
		return sa;
	}

	@Override
	public SecteurActivite retrieveSecteurActivite(Long id) {
		log.info("Fetching secteur activite id={}", id);
		SecteurActivite secteurActivite = secteurActiviteRepository.findById(id).orElse(null);
		if (secteurActivite == null) {
			log.warn("No secteur activite found with id={}", id);
		} else {
			log.debug("Found secteur activite: code={}, libelle={}",
					secteurActivite.getCodeSecteurActivite(), secteurActivite.getLibelleSecteurActivite());
		}
		return secteurActivite;
	}

}
