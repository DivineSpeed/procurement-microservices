package tn.esprit.rh.fournisseur.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.fournisseur.dto.FournisseurDTO;
import tn.esprit.rh.fournisseur.dto.SecteurActiviteDTO;
import tn.esprit.rh.fournisseur.entities.CategorieFournisseur;
import tn.esprit.rh.fournisseur.entities.DetailFournisseur;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;
import tn.esprit.rh.fournisseur.services.IFournisseurService;
import tn.esprit.rh.fournisseur.services.ISecteurActiviteService;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Controller logic of the fournisseur-service endpoints (from the monolith's UpdateEndpointsMockitoTest). */
@ExtendWith(MockitoExtension.class)
class FournisseurControllersMockitoTest {

    @Mock
    private IFournisseurService fournisseurService;
    @Mock
    private ISecteurActiviteService secteurActiviteService;

    @InjectMocks
    private FournisseurRestController fournisseurController;
    @InjectMocks
    private SecteurActiviteController secteurController;

    @Test
    void retrieveFournisseurReturns404WhenItDoesNotExist() {
        when(fournisseurService.retrieveFournisseur(99L)).thenReturn(null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> fournisseurController.retrieveFournisseur(99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode(), "facture-service (Feign) relies on this 404");
    }

    @Test
    void retrieveFournisseurReturnsTheDto() {
        Fournisseur f = new Fournisseur();
        f.setIdFournisseur(1L);
        f.setCode("F1");
        when(fournisseurService.retrieveFournisseur(1L)).thenReturn(f);

        assertEquals("F1", fournisseurController.retrieveFournisseur(1L).getCode());
    }

    @Test
    void modifyFournisseurKeepsSecteursAndDetailId() {
        DetailFournisseur detail = new DetailFournisseur();
        detail.setIdDetailFournisseur(10L);
        Fournisseur existing = new Fournisseur();
        existing.setIdFournisseur(7L);
        existing.setDetailFournisseur(detail);
        existing.setSecteurActivites(new HashSet<>(Collections.singleton(new SecteurActivite())));
        when(fournisseurService.retrieveFournisseur(7L)).thenReturn(existing);
        when(fournisseurService.updateFournisseur(existing)).thenReturn(existing);

        FournisseurDTO result = fournisseurController.modifyFournisseur(new FournisseurDTO(7L, "F1", "Fournisseur",
                CategorieFournisseur.ORDINAIRE, "new@mail.tn", "Tunis", "M1"));

        verify(fournisseurService).updateFournisseur(existing);
        assertEquals(10L, existing.getDetailFournisseur().getIdDetailFournisseur());
        assertEquals(1, existing.getSecteurActivites().size());
        assertEquals("new@mail.tn", result.getEmail());
    }

    @Test
    void addFournisseurAppliesDetailFieldsToTheCreatedDetail() {
        DetailFournisseur created = new DetailFournisseur();
        created.setDateDebutCollaboration(new Date());
        Fournisseur saved = new Fournisseur();
        saved.setIdFournisseur(11L);
        saved.setDetailFournisseur(created);
        when(fournisseurService.addFournisseur(any(Fournisseur.class))).thenReturn(saved);
        when(fournisseurService.updateFournisseur(saved)).thenReturn(saved);

        FournisseurDTO result = fournisseurController.addFournisseur(new FournisseurDTO(null, "F2", "F",
                CategorieFournisseur.CONVENTIONNE, "contact@f2.tn", "Sousse", "M2"));

        verify(fournisseurService).updateFournisseur(saved);
        assertSame(created, saved.getDetailFournisseur(), "the service-created detail is kept");
        assertEquals("contact@f2.tn", result.getEmail());
        assertEquals("Sousse", result.getAdresse());
    }

    @Test
    void addFournisseurWithoutDetailFieldsSavesOnce() {
        Fournisseur saved = new Fournisseur();
        saved.setIdFournisseur(12L);
        when(fournisseurService.addFournisseur(any(Fournisseur.class))).thenReturn(saved);

        fournisseurController.addFournisseur(new FournisseurDTO(null, "F3", "F", CategorieFournisseur.ORDINAIRE, null, null, null));

        verify(fournisseurService, never()).updateFournisseur(any());
    }

    @Test
    void modifySecteurActiviteKeepsFournisseurs() {
        SecteurActivite existing = new SecteurActivite();
        existing.setIdSecteurActivite(1L);
        existing.setFournisseurs(new HashSet<>(Collections.singleton(new Fournisseur())));
        when(secteurActiviteService.retrieveSecteurActivite(1L)).thenReturn(existing);
        when(secteurActiviteService.updateSecteurActivite(existing)).thenReturn(existing);

        SecteurActiviteDTO result = secteurController.modifySecteurActivite(new SecteurActiviteDTO(1L, "S", "Industrie"));

        assertEquals(1, existing.getFournisseurs().size());
        assertEquals("Industrie", result.getLibelleSecteurActivite());
    }
}
