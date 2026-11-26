package tn.esprit.rh.fournisseur.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;
import tn.esprit.rh.fournisseur.repositories.SecteurActiviteRepository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SecteurActiviteServiceImplMockitoTest {

    @Mock
    private SecteurActiviteRepository secteurActiviteRepository;

    @InjectMocks
    private SecteurActiviteServiceImpl secteurActiviteService;

    @Test
    void retrieveAllSecteurActiviteReturnsRepositoryResults() {
        List<SecteurActivite> secteurs = Arrays.asList(new SecteurActivite(), new SecteurActivite());
        when(secteurActiviteRepository.findAll()).thenReturn(secteurs);

        assertEquals(secteurs, secteurActiviteService.retrieveAllSecteurActivite());
        verify(secteurActiviteRepository).findAll();
    }

    @Test
    void addSecteurActiviteSavesAndReturnsSecteur() {
        SecteurActivite secteur = new SecteurActivite();
        when(secteurActiviteRepository.save(secteur)).thenReturn(secteur);

        assertSame(secteur, secteurActiviteService.addSecteurActivite(secteur));
        verify(secteurActiviteRepository).save(secteur);
    }

    @Test
    void deleteSecteurActiviteDeletesById() {
        Long id = 1L;

        secteurActiviteService.deleteSecteurActivite(id);

        verify(secteurActiviteRepository).deleteById(id);
    }

    @Test
    void updateSecteurActiviteSavesAndReturnsSecteur() {
        SecteurActivite secteur = new SecteurActivite();
        when(secteurActiviteRepository.save(secteur)).thenReturn(secteur);

        assertSame(secteur, secteurActiviteService.updateSecteurActivite(secteur));
        verify(secteurActiviteRepository).save(secteur);
    }

    @Test
    void retrieveSecteurActiviteReturnsFoundSecteur() {
        Long id = 1L;
        SecteurActivite secteur = new SecteurActivite();
        when(secteurActiviteRepository.findById(id)).thenReturn(Optional.of(secteur));

        assertSame(secteur, secteurActiviteService.retrieveSecteurActivite(id));
        verify(secteurActiviteRepository).findById(id);
    }

    @Test
    void retrieveSecteurActiviteReturnsNullWhenSecteurDoesNotExist() {
        Long id = 1L;
        when(secteurActiviteRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(secteurActiviteService.retrieveSecteurActivite(id));
        verify(secteurActiviteRepository).findById(id);
    }
}