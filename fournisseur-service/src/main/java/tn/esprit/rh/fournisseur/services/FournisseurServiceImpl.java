package tn.esprit.rh.fournisseur.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.fournisseur.entities.DetailFournisseur;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;
import tn.esprit.rh.fournisseur.repositories.DetailFournisseurRepository;
import tn.esprit.rh.fournisseur.repositories.FournisseurRepository;
import tn.esprit.rh.fournisseur.repositories.SecteurActiviteRepository;

import java.util.Date;
import java.util.List;

@Service
@Log4j2
public class FournisseurServiceImpl implements IFournisseurService {

	@Autowired
	FournisseurRepository fournisseurRepository;
	@Autowired
	DetailFournisseurRepository detailFournisseurRepository;
	// (the monolith also injected ProduitRepository here, unused: removed, produits live in produit-service)
	@Autowired
	SecteurActiviteRepository secteurActiviteRepository;

	@Override
	public List<Fournisseur> retrieveAllFournisseurs() {
		log.info("Fetching all fournisseurs");
		List<Fournisseur> fournisseurs = (List<Fournisseur>) fournisseurRepository.findAll();
		for (Fournisseur fournisseur : fournisseurs) {
			log.debug("Fournisseur id={}, code={}, categorie={}",
					fournisseur.getIdFournisseur(), fournisseur.getCode(), fournisseur.getCategorieFournisseur());
		}
		log.info("Retrieved {} fournisseur(s)", fournisseurs.size());
		return fournisseurs;
	}


	public Fournisseur addFournisseur(Fournisseur f /*Master*/) {
		log.info("Adding fournisseur: code={}", f.getCode());
		DetailFournisseur df= new DetailFournisseur();//Slave
		df.setDateDebutCollaboration(new Date()); //util
		//On affecte le "Slave" au "Master"
		f.setDetailFournisseur(df);
		fournisseurRepository.save(f);
		log.info("Fournisseur added with id={}", f.getIdFournisseur());
		return f;
	}

	private DetailFournisseur  saveDetailFournisseur(Fournisseur f){
		DetailFournisseur df = f.getDetailFournisseur();
		log.debug("Saving detail of fournisseur id={}", f.getIdFournisseur());
		detailFournisseurRepository.save(df);
		return df;
	}

	public Fournisseur updateFournisseur(Fournisseur f) {
		log.info("Updating fournisseur id={}", f.getIdFournisseur());
		DetailFournisseur df = saveDetailFournisseur(f);
		f.setDetailFournisseur(df);
		fournisseurRepository.save(f);
		log.info("Fournisseur id={} updated", f.getIdFournisseur());
		return f;
	}

	@Override
	public void deleteFournisseur(Long fournisseurId) {
		log.info("Deleting fournisseur id={}", fournisseurId);
		fournisseurRepository.deleteById(fournisseurId);
		log.info("Fournisseur id={} deleted", fournisseurId);
	}

	@Override
	public Fournisseur retrieveFournisseur(Long fournisseurId) {
		log.info("Fetching fournisseur id={}", fournisseurId);
		Fournisseur fournisseur = fournisseurRepository.findById(fournisseurId).orElse(null);
		if (fournisseur == null) {
			log.warn("No fournisseur found with id={}", fournisseurId);
		} else {
			log.debug("Found fournisseur: code={}, libelle={}", fournisseur.getCode(), fournisseur.getLibelle());
		}
		return fournisseur;
	}

	@Override
	public void assignSecteurActiviteToFournisseur(Long idSecteurActivite, Long idFournisseur) {
		log.info("Assigning secteur activite id={} to fournisseur id={}", idSecteurActivite, idFournisseur);
		Fournisseur fournisseur = fournisseurRepository.findById(idFournisseur).orElse(null);
		SecteurActivite secteurActivite = secteurActiviteRepository.findById(idSecteurActivite).orElse(null);
		if (fournisseur == null) {
			log.error("Cannot assign: fournisseur id={} not found", idFournisseur);
		}
		if (secteurActivite == null) {
			log.warn("Secteur activite id={} not found", idSecteurActivite);
		}
        fournisseur.getSecteurActivites().add(secteurActivite);
        fournisseurRepository.save(fournisseur);
		log.info("Secteur activite id={} assigned to fournisseur id={}", idSecteurActivite, idFournisseur);
	}



}
