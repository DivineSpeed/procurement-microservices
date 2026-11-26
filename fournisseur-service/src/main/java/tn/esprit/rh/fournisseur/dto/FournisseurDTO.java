package tn.esprit.rh.fournisseur.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tn.esprit.rh.fournisseur.entities.CategorieFournisseur;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class FournisseurDTO {
    private Long idFournisseur;
    private String code;
    private String libelle;
    private CategorieFournisseur categorieFournisseur;
    // Flattened detail fields to avoid exposing the DetailFournisseur entity
    private String email;
    private String adresse;
    private String matricule;
}
