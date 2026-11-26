package tn.esprit.rh.facture.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * A referenced entity does not exist: a local one (facture) or a remote one (produit, fournisseur, operateur,
 * reported as 404 by its service through Feign). Spring MVC answers 404 (the monolith threw NullPointerException).
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotFoundException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public NotFoundException(String type, Long id) {
		super(type + " " + id + " not found");
	}
}
