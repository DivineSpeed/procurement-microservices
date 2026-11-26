package tn.esprit.rh.operateur.entities;

import java.io.Serializable;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Operateur implements Serializable{
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long idOperateur;
	private String nom;
	private String prenom;

	/** BCrypt hash (the monolith stored the clear text); never returned by the API. */
	@JsonIgnore
	private String password;

	// No link to factures any more (the monolith's join table operateur_factures): Facture lives in facture-service
	// (its own database) and references the operateur by id (Facture.operateurId).
}
