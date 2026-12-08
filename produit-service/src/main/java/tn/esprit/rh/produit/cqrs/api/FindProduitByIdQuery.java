package tn.esprit.rh.produit.cqrs.api;

/** Query: one produit of the read model, empty when unknown (GET /produit/retrieve-produit/{id}, facture's Feign). */
public record FindProduitByIdQuery(Long idProduit) {
}
