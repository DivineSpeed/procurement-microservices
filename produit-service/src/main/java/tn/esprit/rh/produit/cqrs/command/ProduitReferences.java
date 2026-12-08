package tn.esprit.rh.produit.cqrs.command;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.rh.produit.cqrs.api.ProduitError;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;
import tn.esprit.rh.produit.repositories.StockRepository;

/**
 * Existence checks for the references a produit command links to. Stock and CategorieProduit are not event-sourced
 * (classic CRUD in the same database): the aggregate asks this bean, injected by Axon as an extra parameter of its
 * @CommandHandler methods (any Spring bean can be resolved that way).
 */
@Component
@RequiredArgsConstructor
public class ProduitReferences {

	private final StockRepository stocks;
	private final CategorieProduitRepository categories;

	public void requireStock(Long idStock) {
		if (idStock == null || !stocks.existsById(idStock)) {
			throw new ProduitException(ProduitError.REFERENCE_NOT_FOUND, "Stock " + idStock + " not found");
		}
	}

	public void requireCategorie(Long idCategorieProduit) {
		if (idCategorieProduit == null || !categories.existsById(idCategorieProduit)) {
			throw new ProduitException(ProduitError.REFERENCE_NOT_FOUND,
					"CategorieProduit " + idCategorieProduit + " not found");
		}
	}
}
