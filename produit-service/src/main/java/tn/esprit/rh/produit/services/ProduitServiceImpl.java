package tn.esprit.rh.produit.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.ProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;

import jakarta.transaction.Transactional;
import java.util.Date;
import java.util.List;

@Service
@Log4j2
public class ProduitServiceImpl implements IProduitService {

	@Autowired
	ProduitRepository produitRepository;
	@Autowired
	StockRepository stockRepository;
	@Autowired
	CategorieProduitRepository categorieProduitRepository;

	@Override
	public List<Produit> retrieveAllProduits() {
		log.info("Fetching all produits");
		List<Produit> produits = (List<Produit>) produitRepository.findAll();
		for (Produit produit : produits) {
			log.debug("Produit id={}, code={}, libelle={}, prix={}",
					produit.getIdProduit(), produit.getCodeProduit(), produit.getLibelleProduit(), produit.getPrix());
		}
		log.info("Retrieved {} produit(s)", produits.size());
		return produits;
	}

	@Transactional
	public Produit addProduit(Produit p) {
		log.info("Adding produit: code={}", p.getCodeProduit());
		log.debug("Produit to save: libelle={}, prix={}", p.getLibelleProduit(), p.getPrix());
		// Set by the server (the monolith never set it: dateCreation stayed empty)
		Date now = new Date();
		p.setDateCreation(now);
		p.setDateDerniereModification(now);
		produitRepository.save(p);
		log.info("Produit added with id={}", p.getIdProduit());
		return p;
	}



	@Override
	public void deleteProduit(Long produitId) {
		log.info("Deleting produit id={}", produitId);
		produitRepository.deleteById(produitId);
		log.info("Produit id={} deleted", produitId);
	}

	@Override
	public Produit updateProduit(Produit p) {
		log.info("Updating produit id={}", p.getIdProduit());
		log.debug("New values: code={}, libelle={}, prix={}", p.getCodeProduit(), p.getLibelleProduit(), p.getPrix());
		p.setDateDerniereModification(new Date());
		Produit saved = produitRepository.save(p);
		log.info("Produit id={} updated", p.getIdProduit());
		return saved;
	}

	@Override
	public Produit retrieveProduit(Long produitId) {
		log.info("Fetching produit id={}", produitId);
		Produit produit = produitRepository.findById(produitId).orElse(null);
		if (produit == null) {
			log.warn("No produit found with id={}", produitId);
		} else {
			log.debug("Found produit: code={}, libelle={}, prix={}",
					produit.getCodeProduit(), produit.getLibelleProduit(), produit.getPrix());
		}
		return produit;
	}

	@Override
	public void assignProduitToStock(Long idProduit, Long idStock) {
		log.info("Assigning produit id={} to stock id={}", idProduit, idStock);
		Produit produit = produitRepository.findById(idProduit).orElse(null);
		Stock stock = stockRepository.findById(idStock).orElse(null);
		if (produit == null) {
			log.error("Cannot assign: produit id={} not found", idProduit);
		}
		if (stock == null) {
			log.warn("Stock id={} not found: the produit will be detached from any stock", idStock);
		}
		produit.setStock(stock);
		produitRepository.save(produit);
		log.info("Produit id={} assigned to stock id={}", idProduit, idStock);
	}


}
