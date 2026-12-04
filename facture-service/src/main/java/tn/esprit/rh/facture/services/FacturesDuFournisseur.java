package tn.esprit.rh.facture.services;

import tn.esprit.rh.facture.entities.Facture;

import java.util.List;

/**
 * Invoices of a fournisseur, read from facture_db. fournisseurVerifie = false when fournisseur-service could not be
 * reached (degraded read: the local invoices are still served, but the fournisseur's existence was not confirmed).
 */
public record FacturesDuFournisseur(List<Facture> factures, boolean fournisseurVerifie) {
}
