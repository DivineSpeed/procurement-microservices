package tn.esprit.rh.achat.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.achat.entities.CategorieFournisseur;
import tn.esprit.rh.achat.entities.DetailFournisseur;
import tn.esprit.rh.achat.entities.Fournisseur;
import tn.esprit.rh.achat.entities.SecteurActivite;
import tn.esprit.rh.achat.repositories.DetailFournisseurRepository;
import tn.esprit.rh.achat.repositories.FournisseurRepository;
import tn.esprit.rh.achat.repositories.ProduitRepository;
import tn.esprit.rh.achat.repositories.SecteurActiviteRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FournisseurServiceImplMockitoTest {

    @Mock
    private FournisseurRepository fournisseurRepository;

    @Mock
    private DetailFournisseurRepository detailFournisseurRepository;

    @Mock
    private ProduitRepository produitRepository;

    @Mock
    private SecteurActiviteRepository secteurActiviteRepository;

    @InjectMocks
    private FournisseurServiceImpl fournisseurService;

    private Fournisseur newFournisseur() {
        Fournisseur f = new Fournisseur();
        f.setCode("F001");
        f.setLibelle("Fournisseur A");
        f.setCategorieFournisseur(CategorieFournisseur.ORDINAIRE);
        f.setSecteurActivites(new HashSet<>());
        return f;
    }

    // ---------------------------------------------------------------
    // retrieveAllFournisseurs
    // ---------------------------------------------------------------

    @Test
    void retrieveAllFournisseursReturnsRepositoryResults() {
        List<Fournisseur> fournisseurs = Arrays.asList(new Fournisseur(), new Fournisseur());
        when(fournisseurRepository.findAll()).thenReturn(fournisseurs);

        List<Fournisseur> result = fournisseurService.retrieveAllFournisseurs();

        assertEquals(2, result.size());
        assertEquals(fournisseurs, result);
        verify(fournisseurRepository).findAll();
    }

    @Test
    void retrieveAllFournisseursReturnsEmptyListWhenNoFournisseur() {
        when(fournisseurRepository.findAll()).thenReturn(Collections.emptyList());

        List<Fournisseur> result = fournisseurService.retrieveAllFournisseurs();

        assertTrue(result.isEmpty());
        verify(fournisseurRepository).findAll();
    }

    // ---------------------------------------------------------------
    // addFournisseur
    // ---------------------------------------------------------------

    @Test
    void addFournisseurCreatesDetailAndSavesFournisseur() {
        Fournisseur fournisseur = newFournisseur();

        Fournisseur result = fournisseurService.addFournisseur(fournisseur);

        assertSame(fournisseur, result);
        assertNotNull(result.getDetailFournisseur());
        assertNotNull(result.getDetailFournisseur().getDateDebutCollaboration());
        assertEquals(CategorieFournisseur.ORDINAIRE, result.getCategorieFournisseur());
        verify(fournisseurRepository).save(fournisseur);
    }

    @Test
    void addFournisseurReplacesExistingDetail() {
        Fournisseur fournisseur = newFournisseur();
        DetailFournisseur ancien = new DetailFournisseur();
        fournisseur.setDetailFournisseur(ancien);

        Fournisseur result = fournisseurService.addFournisseur(fournisseur);

        assertNotSame(ancien, result.getDetailFournisseur());
        assertNotNull(result.getDetailFournisseur().getDateDebutCollaboration());
        verify(fournisseurRepository).save(fournisseur);
    }

    // ---------------------------------------------------------------
    // updateFournisseur
    // ---------------------------------------------------------------

    @Test
    void updateFournisseurSavesDetailThenFournisseur() {
        DetailFournisseur detail = new DetailFournisseur();
        Fournisseur fournisseur = newFournisseur();
        fournisseur.setDetailFournisseur(detail);

        Fournisseur result = fournisseurService.updateFournisseur(fournisseur);

        assertSame(fournisseur, result);
        assertSame(detail, result.getDetailFournisseur());

        InOrder order = inOrder(detailFournisseurRepository, fournisseurRepository);
        order.verify(detailFournisseurRepository).save(detail);
        order.verify(fournisseurRepository).save(fournisseur);
    }

    // ---------------------------------------------------------------
    // deleteFournisseur
    // ---------------------------------------------------------------

    @Test
    void deleteFournisseurDeletesById() {
        Long id = 1L;

        fournisseurService.deleteFournisseur(id);

        verify(fournisseurRepository).deleteById(id);
    }

    // ---------------------------------------------------------------
    // retrieveFournisseur
    // ---------------------------------------------------------------

    @Test
    void retrieveFournisseurReturnsFoundFournisseur() {
        Long id = 1L;
        Fournisseur fournisseur = newFournisseur();
        when(fournisseurRepository.findById(id)).thenReturn(Optional.of(fournisseur));

        assertSame(fournisseur, fournisseurService.retrieveFournisseur(id));
        verify(fournisseurRepository).findById(id);
    }

    @Test
    void retrieveFournisseurReturnsNullWhenNotFound() {
        Long id = 99L;
        when(fournisseurRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(fournisseurService.retrieveFournisseur(id));
        verify(fournisseurRepository).findById(id);
    }

    // ---------------------------------------------------------------
    // assignSecteurActiviteToFournisseur
    // ---------------------------------------------------------------

    @Test
    void assignSecteurActiviteToFournisseurAddsSecteurAndSaves() {
        Long idFournisseur = 1L;
        Long idSecteur = 2L;
        Fournisseur fournisseur = newFournisseur();
        SecteurActivite secteur = new SecteurActivite();

        when(fournisseurRepository.findById(idFournisseur)).thenReturn(Optional.of(fournisseur));
        when(secteurActiviteRepository.findById(idSecteur)).thenReturn(Optional.of(secteur));

        fournisseurService.assignSecteurActiviteToFournisseur(idSecteur, idFournisseur);

        assertEquals(1, fournisseur.getSecteurActivites().size());
        assertTrue(fournisseur.getSecteurActivites().contains(secteur));
        verify(fournisseurRepository).save(fournisseur);
    }

    @Test
    void assignSecteurActiviteToFournisseurThrowsWhenFournisseurNotFound() {
        when(fournisseurRepository.findById(99L)).thenReturn(Optional.empty());
        when(secteurActiviteRepository.findById(2L)).thenReturn(Optional.of(new SecteurActivite()));

        // Le service ne gère pas ce cas : NullPointerException attendue
        assertThrows(NullPointerException.class,
                () -> fournisseurService.assignSecteurActiviteToFournisseur(2L, 99L));

        verify(fournisseurRepository, never()).save(any(Fournisseur.class));
    }

    @Test
    void assignSecteurActiviteToFournisseurThrowsWhenSecteursSetIsNull() {
        Fournisseur fournisseur = newFournisseur();
        fournisseur.setSecteurActivites(null);

        when(fournisseurRepository.findById(1L)).thenReturn(Optional.of(fournisseur));
        when(secteurActiviteRepository.findById(2L)).thenReturn(Optional.of(new SecteurActivite()));

        assertThrows(NullPointerException.class,
                () -> fournisseurService.assignSecteurActiviteToFournisseur(2L, 1L));

        verify(fournisseurRepository, never()).save(any(Fournisseur.class));
    }
}