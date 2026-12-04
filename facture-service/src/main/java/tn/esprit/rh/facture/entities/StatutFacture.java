package tn.esprit.rh.facture.entities;

/**
 * Lifecycle of an invoice with respect to the services it depends on (fallback of #35):
 *  - VALIDEE: fournisseur checked and lines priced (the normal case, and every invoice created before #35);
 *  - EN_ATTENTE: accepted while a dependency was unavailable; amounts not computed yet; completed automatically by
 *    FactureRevalidationJob as soon as the dependency answers again;
 *  - REJETEE: a reference turned out not to exist when it was finally checked (reason in motifStatut).
 */
public enum StatutFacture {
	VALIDEE,
	EN_ATTENTE,
	REJETEE
}
