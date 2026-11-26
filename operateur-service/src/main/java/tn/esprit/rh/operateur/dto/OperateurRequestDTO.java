package tn.esprit.rh.operateur.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Separate request DTO that includes the password field for create/update operations
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class OperateurRequestDTO {
    private Long idOperateur;
    private String nom;
    private String prenom;
    private String password;
}
