package tn.esprit.rh.produit.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;

import java.util.List;

@Service
@Log4j2
public class CategorieProduitServiceImpl implements ICategorieProduitService {


	@Autowired
	CategorieProduitRepository categorieProduitRepository;
	@Override
	public List<CategorieProduit> retrieveAllCategorieProduits() {
		log.info("Fetching all categories produit");
		List<CategorieProduit> categories = categorieProduitRepository.findAll();
		for (CategorieProduit categorie : categories) {
			log.debug("CategorieProduit id={}, code={}, libelle={}",
					categorie.getIdCategorieProduit(), categorie.getCodeCategorie(), categorie.getLibelleCategorie());
		}
		log.info("Retrieved {} categorie(s) produit", categories.size());
		return categories;
	}

	@Override
	public CategorieProduit addCategorieProduit(CategorieProduit cp) {
		log.info("Adding categorie produit: code={}", cp.getCodeCategorie());
		categorieProduitRepository.save(cp);
		log.info("CategorieProduit added with id={}", cp.getIdCategorieProduit());
		return cp;
	}

	@Override
	public void deleteCategorieProduit(Long id) {
		log.info("Deleting categorie produit id={}", id);
		categorieProduitRepository.deleteById(id);
		log.info("CategorieProduit id={} deleted", id);
	}

	@Override
	public CategorieProduit updateCategorieProduit(CategorieProduit cp) {
		log.info("Updating categorie produit id={}", cp.getIdCategorieProduit());
		log.debug("New values: code={}, libelle={}", cp.getCodeCategorie(), cp.getLibelleCategorie());
		categorieProduitRepository.save(cp);
		log.info("CategorieProduit id={} updated", cp.getIdCategorieProduit());
		return cp;
	}

	@Override
	public CategorieProduit retrieveCategorieProduit(Long id) {
		log.info("Fetching categorie produit id={}", id);
		CategorieProduit categorieProduit = categorieProduitRepository.findById(id).orElse(null);
		if (categorieProduit == null) {
			log.warn("No categorie produit found with id={}", id);
		} else {
			log.debug("Found categorie produit: code={}, libelle={}",
					categorieProduit.getCodeCategorie(), categorieProduit.getLibelleCategorie());
		}
		return categorieProduit;
	}

}
