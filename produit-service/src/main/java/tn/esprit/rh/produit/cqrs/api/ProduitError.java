package tn.esprit.rh.produit.cqrs.api;

/**
 * Why a produit command was refused. Travels as the "details" of Axon's CommandExecutionException (a plain String,
 * serialized with the messages), so the REST layer can answer the right status even when the command was handled
 * by another instance through Axon Server (the exception type itself does not cross the network).
 */
public enum ProduitError {
	/** unknown or deleted produit -> 404 */
	NOT_FOUND,
	/** a business rule is broken (code required, prix > 0) -> 400 */
	INVALID,
	/** the stock or categorie to link does not exist -> 404 */
	REFERENCE_NOT_FOUND
}
