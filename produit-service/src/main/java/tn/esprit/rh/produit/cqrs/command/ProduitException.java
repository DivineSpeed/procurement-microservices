package tn.esprit.rh.produit.cqrs.command;

import lombok.Getter;
import tn.esprit.rh.produit.cqrs.api.ProduitError;

/** A produit command refused by a business rule or a missing reference. Turned into a coded
 *  CommandExecutionException by CommandErrorInterceptor. */
@Getter
public class ProduitException extends RuntimeException {

	private final ProduitError error;

	public ProduitException(ProduitError error, String message) {
		super(message);
		this.error = error;
	}
}
