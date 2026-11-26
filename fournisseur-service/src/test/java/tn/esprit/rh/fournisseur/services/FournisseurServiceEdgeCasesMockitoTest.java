package tn.esprit.rh.fournisseur.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.repositories.DetailFournisseurRepository;
import tn.esprit.rh.fournisseur.repositories.FournisseurRepository;
import tn.esprit.rh.fournisseur.repositories.SecteurActiviteRepository;

import java.util.HashSet;
import java.util.Optional;

import static org.mockito.Mockito.*;

/** Edge cases of the fournisseur-service services (from the monolith's ServiceEdgeCasesMockitoTest). */
@ExtendWith(MockitoExtension.class)
class FournisseurServiceEdgeCasesMockitoTest {

    @Mock
    private FournisseurRepository fournisseurRepository;
    @Mock
    private DetailFournisseurRepository detailFournisseurRepository;
    @Mock
    private SecteurActiviteRepository secteurActiviteRepository;

    @InjectMocks
    private FournisseurServiceImpl fournisseurService;

    @Test
    void assignMissingSecteurStillSavesTheFournisseur() {
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setSecteurActivites(new HashSet<>());
        when(fournisseurRepository.findById(1L)).thenReturn(Optional.of(fournisseur));
        when(secteurActiviteRepository.findById(5L)).thenReturn(Optional.empty());

        fournisseurService.assignSecteurActiviteToFournisseur(5L, 1L);

        verify(fournisseurRepository).save(fournisseur);
    }
}
