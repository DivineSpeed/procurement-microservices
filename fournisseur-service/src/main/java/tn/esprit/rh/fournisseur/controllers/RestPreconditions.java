package tn.esprit.rh.fournisseur.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Shared checks for the modify-* endpoints: 400 when the id is missing, 404 when the entity does not exist. */
final class RestPreconditions {

	private RestPreconditions() {}

	static Long requireId(Long id, String field) {
		if (id == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required");
		}
		return id;
	}

	static <T> T requireFound(T entity, String type, Long id) {
		if (entity == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
		}
		return entity;
	}
}
